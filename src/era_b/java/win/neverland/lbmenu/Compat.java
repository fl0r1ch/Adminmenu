package win.neverland.lbmenu;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import org.lwjgl.glfw.GLFW;

/** Minecraft 1.21.9 – 1.21.11 (появились категории клавиш-объектов и события ввода) */
final class Compat {
    static KeyMapping createOpenKey() {
        KeyMapping.Category cat = KeyMapping.Category.register(ResourceLocation.fromNamespaceAndPath("litebansmenu", "main"));
        return new KeyMapping("key.litebansmenu.open", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_B, cat);
    }

    /** Клик мышью по открытому чату: ПКМ / ЛКМ по нику открывает меню. */
    static void registerChatClick() {
        ScreenEvents.AFTER_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
            if (screen instanceof ChatScreen) {
                ScreenMouseEvents.allowMouseClick(screen).register((s, click) -> !ChatClick.handle(client, click.x(), click.y(), click.button()));
            }
        });
    }

    /** Стиль текста чата под курсором (с кликом/подсказкой), либо null. */
    static Style chatStyleAt(Minecraft mc, double x, double y) {
        return mc.gui.getChat().getClickedComponentStyleAt(x, y);
    }
}
