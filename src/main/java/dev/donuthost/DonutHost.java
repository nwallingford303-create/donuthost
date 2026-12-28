package dev.donuthost;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;
import org.slf4j.*;

public class DonutHost implements ClientModInitializer {
    public static final Logger LOG = LoggerFactory.getLogger("donuthost");

    @Override
    public void onInitializeClient() {
        State.load();
        KeyMapping.Category cat = KeyMapping.Category.register(Identifier.fromNamespaceAndPath("donuthost", "main"));
        KeyMapping menu = key("menu", GLFW.GLFW_KEY_RIGHT_SHIFT, cat);
        KeyMapping end = key("end", InputConstants.UNKNOWN.getValue(), cat);
        KeyMapping hide = key("hide", InputConstants.UNKNOWN.getValue(), cat);

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (menu.consumeClick()) mc.setScreen(new Menu());
            while (end.consumeClick()) State.finish();
            while (hide.consumeClick()) State.hidden = !State.hidden;
            if (State.running() && System.currentTimeMillis() >= State.endsAt) State.finish();
        });
        ClientReceiveMessageEvents.GAME.register((msg, actionBar) -> {
            if (!actionBar) Chat.game(ChatFormatting.stripFormatting(msg.getString()));
        });
        ClientReceiveMessageEvents.CHAT.register((msg, signed, sender, params, time) ->
                Chat.game(ChatFormatting.stripFormatting(msg.getString())));
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("donuthost", "overlay"),
                (g, delta) -> hud(g));
    }

    private static KeyMapping key(String id, int code, KeyMapping.Category cat) {
        return KeyBindingHelper.registerKeyBinding(
                new KeyMapping("key.donuthost." + id, InputConstants.Type.KEYSYM, code, cat));
    }

    private static void hud(GuiGraphics g) {
        if (State.hidden) return;
        Minecraft mc = Minecraft.getInstance();
        int w = g.guiWidth(), h = g.guiHeight();
        Theme t = Theme.current();

        double p = State.today();
        g.drawString(mc.font, "Profit today: " + (p < 0 ? "-$" : "+$") + State.money(Math.abs(p)),
                4, 4, p < 0 ? 0xFFFF5555 : 0xFF55FF55);

        int y = h / 2 - 40;
        for (String line : Twitch.lines) {
            g.drawString(mc.font, mc.font.plainSubstrByWidth(line, 140), 4, y, 0xFFFFFFFF);
            y += 10;
        }

        long now = System.currentTimeMillis();
        if (!State.running() && now >= State.resultUntil) return;
        int bw = 190, bh = 58;
        int pos = State.save.position;
        int x = pos == 1 ? 4 : pos == 2 ? w - bw - 4 : (w - bw) / 2;
        int by = pos == 3 ? h / 2 - bh - 10 : pos == 1 ? 16 : 4;
        g.fill(x, by, x + bw, by + bh, 0xD0000000 | t.panel);
        g.fill(x, by, x + bw, by + 2, 0xFF000000 | t.accent);
        g.renderItem(State.prize, x + 6, by + 8);
        String title = (State.auction ? "Auction: " : "Giveaway: ") + State.amount + "x "
                + State.prize.getHoverName().getString();
        g.drawString(mc.font, mc.font.plainSubstrByWidth(title, bw - 34), x + 28, by + 8, 0xFF000000 | t.accent);
        long s = Math.max(0, (State.endsAt - now + 999) / 1000);
        String status = State.running() ? String.format("%d:%02d left", s / 60, s % 60) : State.result;
        g.drawString(mc.font, status, x + 28, by + 20, 0xFFFFFFFF);
        String info = State.auction
                ? (State.topBidder.isEmpty() ? "/pay " + mc.getUser().getName() + " <amount>" : "Top: " + State.topBidder + " $" + State.money(State.topBid))
                : State.entries.size() + " joined - type !join";
        g.drawString(mc.font, info, x + 6, by + 33, 0xFFFFFFFF);
        if (!State.auction) {
            String names = String.join(", ", State.entries.values().stream()
                    .skip(Math.max(0, State.entries.size() - 4)).toList());
            g.drawString(mc.font, mc.font.plainSubstrByWidth(names, bw - 12), x + 6, by + 45, 0xFFAAAAAA);
        }
    }
}
