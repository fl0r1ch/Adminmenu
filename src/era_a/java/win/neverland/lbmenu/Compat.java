package win.neverland.lbmenu;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import org.lwjgl.glfw.GLFW;

/** Minecraft 1.21.1 – 1.21.8 */
final class Compat {
    static KeyMapping createOpenKey() {
        return new KeyMapping("key.litebansmenu.open", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_B, "key.categories.litebansmenu");
    }
}
