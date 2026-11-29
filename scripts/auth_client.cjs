'use strict';

const assert = require('node:assert/strict');
const { createHash, createHmac } = require('node:crypto');
const mc = require('minecraft-protocol');

const [version, gamePort, callbackPort] = process.argv.slice(2);
const secret = 'sast-login-smoke-test-secret';

function offlineUuid(username) {
    const bytes = createHash('md5').update('OfflinePlayer:' + username).digest();
    bytes[6] = (bytes[6] & 0x0f) | 0x30;
    bytes[8] = (bytes[8] & 0x3f) | 0x80;
    const hex = bytes.toString('hex');
    return [hex.slice(0, 8), hex.slice(8, 12), hex.slice(12, 16), hex.slice(16, 20), hex.slice(20)].join('-');
}

function tokenFor(username) {
    const header = Buffer.from(JSON.stringify({ alg: 'HS256', typ: 'JWT' })).toString('base64url');
    const claims = {
        uuid: offlineUuid(username), type: 'sast', user_id: 'smoke-test', name: 'Smoke Test',
        exp: Math.floor(Date.now() / 1000) + 60,
    };
    const payload = Buffer.from(JSON.stringify(claims)).toString('base64url');
    const text = header + '.' + payload;
    return text + '.' + createHmac('sha256', secret).update(text).digest('base64url');
}

function connect(username) {
    // Both releases use protocol 760. minecraft-data 3.119 resolves the 1.19.1 name to 1.19.
    const protocolVersion = version === '1.19.1' ? '1.19.2' : version;
    const client = mc.createClient({
        host: '127.0.0.1', port: Number(gamePort), username, version: protocolVersion, auth: 'offline',
    });
    const messages = [];
    const positions = [];
    let mode;
    let failure;
    const recordChat = (event) => {
        const value = event.formattedMessage;
        messages.push(typeof value === 'string' ? value : JSON.stringify(value));
    };
    client.on('systemChat', recordChat);
    client.on('playerChat', recordChat);
    client.on('ping', (event) => {
        if (client.state === mc.states.CONFIGURATION) {
            client.write('pong', { id: event.id });
        }
    });
    client.on('game_state_change', (event) => {
        if (event.reason === 'change_game_mode' || event.reason === 3) {
            mode = event.gameMode;
        }
    });
    client.on('position', (event) => {
        positions.push(event);
        if (event.teleportId !== undefined) {
            client.write('teleport_confirm', {
                teleportId: event.teleportId, x: event.x, y: event.y, z: event.z,
                yRot: event.yaw, xRot: event.pitch,
            });
        }
    });
    client.on('error', (error) => { failure = error; });
    client.on('end', (reason) => { failure ??= new Error('Client disconnected: ' + reason); });

    async function waitFor(condition, description) {
        const deadline = Date.now() + 20000;
        while (!condition()) {
            if (failure) throw failure;
            if (Date.now() >= deadline) {
                throw new Error('Timed out waiting for ' + description + '. Mode ' + mode + '. Messages ' + messages.join(' | '));
            }
            await new Promise((resolve) => setTimeout(resolve, 50));
        }
    }

    const saw = (text) => messages.some((message) => message.includes(text));
    async function checkMovementRestriction() {
        await waitFor(() => positions.length > 0, 'initial player position');
        const origin = positions.at(-1);
        const positionCount = positions.length;
        client.write('position', {
            x: origin.x + 1, y: origin.y, z: origin.z, onGround: true, flags: { onGround: true },
        });
        await waitFor(() => positions.length > positionCount, 'server movement correction');
        const correction = positions.at(-1);
        assert.equal(correction.x, origin.x);
        assert.equal(correction.z, origin.z);
    }

    return {
        client,
        checkMovementRestriction,
        saw,
        waitFor,
        ready: () => waitFor(() => mode === 3 && saw('尚未验证第三方平台'), 'spectator mode and the authentication prompt'),
        survival: () => waitFor(() => mode === 0 && saw('验证成功'), 'authentication and survival mode'),
    };
}

async function testBind() {
    const player = connect('SastLoginBind');
    try {
        await player.ready();
        await player.checkMovementRestriction();
        player.client.chat('/migrate SastSmokeDummy');
        player.client.chat('/bind invalid-token');
        await player.waitFor(() => player.saw('token 验证失败'), 'invalid JWT rejection');
        assert.equal(player.saw('仅限已验证的正版用户'), false, 'migration executed before authentication');

        player.client.chat('/bind ' + tokenFor(player.client.username));
        await player.survival();
        await player.waitFor(() => player.saw('绑定成功'), 'the bind command response');
        player.client.chat('/migrate SastSmokeDummy');
        await player.waitFor(() => player.saw('仅限已验证的正版用户'), 'offline migration rejection after authentication');
    } finally {
        player.client.end();
    }
}

async function testCallback() {
    const player = connect('SastLoginHttp');
    try {
        await player.ready();
        const uri = 'http://127.0.0.1:' + callbackPort + '/';
        const response = await fetch(uri, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({
                uuid: offlineUuid(player.client.username),
                sast_id: 'smoke-test',
                sast_name: 'Smoke Test',
            }),
        });
        assert.equal(response.status, 200);
        assert.equal(await response.text(), 'ok');
        await player.survival();
    } finally {
        player.client.end();
    }
}

(async () => {
    await testBind();
    await testCallback();
    console.log('PASS login, movement and command restrictions, JWT bind, HTTP callback, and game mode changes');
})().catch((error) => {
    console.error(error);
    process.exitCode = 1;
});
