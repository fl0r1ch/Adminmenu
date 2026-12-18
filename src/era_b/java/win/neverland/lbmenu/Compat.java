package win.neverland.lbmenu;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.ResourceLocation;
import org.lwjgl.glfw.GLFW;

/** Minecraft 1.21.9 – 1.21.11 (появились категории клавиш-объектов) */
final class Compat {
    static KeyMapping createOpenKey() {
        KeyMapping.Category cat = KeyMapping.Category.register(ResourceLocation.fromNamespaceAndPath("litebansmenu", "main"));
        return new KeyMapping("key.litebansmenu.open", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_B, cat);
    }
}
