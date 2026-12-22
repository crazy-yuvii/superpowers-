package com.draco.superpowers.client;

import com.draco.superpowers.data.ModAttachments;
import com.draco.superpowers.data.PlayerPowerData;
import com.draco.superpowers.power.PowerType;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

import java.util.List;

/**
 * Clean dark glassmorphism HUD overlay for Minecraft 26.3 (GuiGraphicsExtractor).
 * Press H to toggle off cleanly for thumbnails or cinematic SMP shots.
 */
public final class PowerHudOverlay {
    private static boolean hudEnabled = true;

    public static void toggleHud() {
        hudEnabled = !hudEnabled;
    }

    public static void extract(GuiGraphicsExtractor graphics, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (!hudEnabled || mc.player == null || mc.gui.hud.isHidden()) return;

        PlayerPowerData data = ModAttachments.get(mc.player);
        List<PowerType> unlocked = data.unlockedOrdered();
        if (unlocked.isEmpty()) return;

        PowerType active = data.activePower();
        if (active == null) return;

        Font font = mc.font;
        int panelW = 148;
        int panelH = 44 + (unlocked.size() > 1 ? 14 : 0);
        int x = 10;
        int y = graphics.guiHeight() - panelH - 12;

        // Dark translucent glass card + subtle border
        graphics.fill(x, y, x + panelW, y + panelH, 0xB811131A);
        int accent = data.isSuppressed() ? 0xFFDC2626 : active.argbColor();
        graphics.fill(x, y, x + panelW, y + 2, accent);

        int tier = data.getTier(active);
        String header = active.displayName() + " [T" + tier + "]";
        graphics.text(font, Component.literal(header), x + 7, y + 7, accent, true);

        // Energy bar
        int barX = x + 7;
        int barY = y + 20;
        int barW = panelW - 14;
        int barH = 7;
        graphics.fill(barX, barY, barX + barW, barY + barH, 0xFF232735);
        int fillW = Math.round((data.energy() / PlayerPowerData.MAX_ENERGY) * barW);
        graphics.fill(barX, barY, barX + fillW, barY + barH, accent);

        String status = data.isSuppressed()
            ? "SUPPRESSED (" + (data.suppressedTicksRemaining() / 20 + 1) + "s)"
            : "[R] Primary  [V] Alt  [G] Swap";
        graphics.text(font, Component.literal(status), x + 7, y + 31, 0xFFCBD5E1, false);

        // Stacked powers strip (shows all owned powers & tiers at a glance)
        if (unlocked.size() > 1) {
            int chipX = x + 7;
            int chipY = y + 43;
            for (PowerType p : unlocked) {
                int pColor = (p == active) ? p.argbColor() : 0xFF64748B;
                String shortTag = p.id().substring(0, Math.min(3, p.id().length())).toUpperCase() + data.getTier(p);
                graphics.text(font, Component.literal(shortTag), chipX, chipY, pColor, false);
                chipX += font.width(shortTag) + 6;
            }
        }
    }
}
