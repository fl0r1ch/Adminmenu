package win.neverland.lbmenu;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.network.chat.Style;
import org.lwjgl.glfw.GLFW;

/** Minecraft 1.21.1 – 1.21.8 */
final class Compat {
    static KeyMapping createOpenKey() {
        return new KeyMapping("key.litebansmenu.open", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_B, "key.categories.litebansmenu");
    }

    /** Клик мышью по открытому чату: ПКМ / ЛКМ по нику открывает меню. */
    static void registerChatClick() {
        ScreenEvents.AFTER_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
            if (screen instanceof ChatScreen) {
                ScreenMouseEvents.allowMouseClick(screen).register((s, x, y, button) -> !ChatClick.handle(client, x, y, button));
            }
        });
    }

    /** Стиль текста чата под курсором (с кликом/подсказкой), либо null. */
    static Style chatStyleAt(Minecraft mc, double x, double y) {
        return mc.gui.getChat().getClickedComponentStyleAt(x, y);
    }
}
