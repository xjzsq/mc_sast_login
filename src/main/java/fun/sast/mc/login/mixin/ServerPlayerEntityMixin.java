package fun.sast.mc.login.mixin;

import fun.sast.mc.login.utils.PlayerAuth;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

//? if >= 26.1 {
/*import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
*///?} else {
import net.minecraft.server.network.ServerPlayerEntity;
//? if < 1.14.3 {
/*import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
*///?} else {
import net.minecraft.text.ClickEvent;
//? if < 1.16 {
/*import net.minecraft.text.Text;
*///?} else {
import net.minecraft.text.MutableText;
//?}
//?}
//?}

import java.net.URI;

import static fun.sast.mc.login.utils.MinecraftCompat.setSpectator;
import static fun.sast.mc.login.utils.MinecraftCompat.text;

//? if >= 26.1 {
/*@Mixin(ServerPlayer.class)
*///?} else {
@Mixin(ServerPlayerEntity.class)
//?}
public abstract class ServerPlayerEntityMixin implements PlayerAuth {
    @Unique
    //? if >= 26.1 {
    /*private final ServerPlayer sastLogin$player = (ServerPlayer) (Object) this;
    *///?} else {
    private final ServerPlayerEntity sastLogin$player = (ServerPlayerEntity) (Object) this;
    //?}

    @Unique
    private long sastLogin$lastAuthMessage;

    @Unique
    private volatile boolean sastLogin$authenticated;

    @Override
    public boolean sastLogin$isAuthenticated() {
        return sastLogin$authenticated;
    }

    @Override
    public void sastLogin$setAuthenticated(boolean authenticated) {
        sastLogin$authenticated = authenticated;
    }

    @Override
    public void sastLogin$sendAuthMessage() {
        long now = System.nanoTime();
        if (sastLogin$lastAuthMessage != 0 && now - sastLogin$lastAuthMessage < 10_000_000_000L) {
            return;
        }
        sastLogin$lastAuthMessage = now;
        String prompt = "您的 UUID 尚未验证第三方平台 ID，请访问以下链接进行验证：";
        //? if >= 26.1 {
        /*String url = "https://mc.01z.cc/oauth?uuid=" + sastLogin$player.getUUID();
        Component link = Component.literal(url).withStyle(style -> style
                .withClickEvent(new ClickEvent.OpenUrl(URI.create(url))).withUnderlined(true));
        sastLogin$player.sendSystemMessage(Component.literal(prompt).append(link));
        *///?} else {
        String url = "https://mc.01z.cc/oauth?uuid=" + sastLogin$player.getUuid();
        //? if < 1.14.3 {
        /*Component link = text(url);
        link.getStyle().setClickEvent(new ClickEvent(ClickEvent.Action.OPEN_URL, url)).setUnderline(true);
        sastLogin$player.addChatMessage(text(prompt).append(link), false);
        *///?} else if < 1.16 {
        /*Text link = text(url);
        link.getStyle().setClickEvent(new ClickEvent(ClickEvent.Action.OPEN_URL, url)).setUnderline(true);
        sastLogin$player.addChatMessage(text(prompt).append(link), false);
        *///?} else if < 1.17 {
        /*MutableText link = text(url).styled(style -> style.withClickEvent(new ClickEvent(ClickEvent.Action.OPEN_URL, url)));
        sastLogin$player.sendMessage(text(prompt).append(link), false);
        *///?} else if < 1.21.5 {
        /*MutableText link = text(url).styled(style -> style.withClickEvent(new ClickEvent(ClickEvent.Action.OPEN_URL, url)).withUnderline(true));
        sastLogin$player.sendMessage(text(prompt).append(link), false);
        *///?} else {
        MutableText link = text(url).styled(style -> style.withClickEvent(new ClickEvent.OpenUrl(URI.create(url))).withUnderline(true));
        sastLogin$player.sendMessage(text(prompt).append(link), false);
        //?}
        //?}
    }

    @Override
    public void sastLogin$sendAuthOKMessage() {
        sastLogin$sendMessage("验证成功！Enjoy your game~");
    }

    @Override
    public void sastLogin$sendPremiumAuthOKMessage() {
        sastLogin$sendMessage("验证并绑定成功！Enjoy your game~");
        sastLogin$sendMessage("可通过 /migrate <离线用户名> 命令迁移离线数据到当前账号");
    }

    @Unique
    private void sastLogin$sendMessage(String message) {
        //? if >= 26.1 {
        /*sastLogin$player.sendSystemMessage(text(message));
        *///?} else if < 1.16 {
        /*sastLogin$player.addChatMessage(text(message), false);
        *///?} else {
        sastLogin$player.sendMessage(text(message), false);
        //?}
    }

    //? if >= 26.1 {
    /*@Inject(method = "restoreFrom", at = @At("RETURN"))
    private void copyFrom(ServerPlayer oldPlayer, boolean alive, CallbackInfo ci) {
    *///?} else {
    @Inject(method = "copyFrom", at = @At("RETURN"))
    private void copyFrom(ServerPlayerEntity oldPlayer, boolean alive, CallbackInfo ci) {
    //?}
        sastLogin$setAuthenticated(((PlayerAuth) oldPlayer).sastLogin$isAuthenticated());
        if (!sastLogin$isAuthenticated()) {
            setSpectator(sastLogin$player);
        }
    }
}
