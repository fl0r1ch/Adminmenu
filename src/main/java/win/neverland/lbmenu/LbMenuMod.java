package win.neverland.lbmenu;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

import java.nio.file.Path;

public final class LbMenuMod implements ClientModInitializer {
    private static KeyMapping openKey;

    @Override
    public void onInitializeClient() {
        Path dir = FabricLoader.getInstance().getConfigDir().resolve("litebansmenu");
        Config.load(dir);
        Presets.load(dir);
        ChatTracker.init();
        Compat.registerChatClick();
        openKey = KeyBindingHelper.registerKeyBinding(Compat.createOpenKey());
        ClientTickEvents.START_CLIENT_TICK.register(LbMenuMod::tick);
    }

    /** Срабатывает в начале тика, до обработки клавиш игрой, поэтому ПКМ можно "забрать" себе в любом режиме игры. */
    private static void tick(Minecraft mc) {
        if (mc.player == null || mc.level == null || mc.screen != null) return;

        if (openKey.consumeClick()) {
            while (openKey.consumeClick()) { }
            mc.setScreen(new MenuScreen(targetNick(mc)));
            return;
        }

        Config c = Config.get();
        // Shift + ПКМ по игроку: радиальное меню (нажал один раз, отпустил клавиши, дальше кликаешь мышью)
        if (c.radial && mc.options.keyShift.isDown()) {
            String rn = targetNick(mc);
            if (!rn.isEmpty() && mc.options.keyUse.consumeClick()) {
                while (mc.options.keyUse.consumeClick()) { }
                mc.setScreen(new RadialScreen(rn));
                return;
            }
        }
        if (!c.rmbEnabled) return;
        String nick = targetNick(mc);
        if (nick.isEmpty()) return;
        if (c.requireShift && !mc.options.keyShift.isDown()) return;
        if (mc.options.keyUse.consumeClick()) {
            while (mc.options.keyUse.consumeClick()) { }
            mc.setScreen(new MenuScreen(nick));
        }
    }

    /** Ник игрока под прицелом или пустая строка. NPC с "странными" именами пропускаются. */
    private static String targetNick(Minecraft mc) {
        HitResult hr = mc.hitResult;
        if (hr instanceof EntityHitResult ehr && ehr.getEntity() instanceof Player p && p != mc.player) {
            String n = p.getName().getString();
            if (n.matches("[A-Za-z0-9_.]{1,16}")) return n;
        }
        return "";
    }

    public static void send(String command) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        if (command.startsWith("/")) command = command.substring(1);
        mc.player.connection.sendCommand(command);
    }
}
