package dev.donuthost;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import java.util.*;

public class Menu extends Screen {
    private static final String[] TABS = {"Giveaway", "Auction", "Stream", "Money", "Themes", "Settings"};
    private static final String[] POSITIONS = {"Top middle", "Top left", "Top right", "Middle"};
    private static final Set<String> BANNED = Set.of("air", "command_block", "chain_command_block",
            "repeating_command_block", "command_block_minecart", "structure_block", "structure_void",
            "jigsaw", "barrier", "light", "debug_stick", "knowledge_book", "dragon_egg",
            "test_block", "test_instance_block");
    private static final int W = 400, H = 232, ROWS = 5;

    private static int tab, page;
    private static String search = "", qty = "1", minutes = "5";
    private static Item selected;
    private int left, top;

    public Menu() { super(Component.literal("Donut Host")); }

    private void button(String label, int x, int y, int w, Runnable action) {
        addRenderableWidget(Button.builder(Component.literal(label), b -> action.run())
                .bounds(left + x, top + y, w, 18).build());
    }

    private EditBox box(String value, int x, int y, int w) {
        EditBox e = new EditBox(font, left + x, top + y, w, 16, Component.empty());
        e.setMaxLength(40);
        e.setValue(value);
        return addRenderableWidget(e);
    }

    private List<Item> matches() {
        String q = search.toLowerCase(Locale.ROOT);
        return BuiltInRegistries.ITEM.stream().filter(i -> {
            String id = BuiltInRegistries.ITEM.getKey(i).getPath();
            return !BANNED.contains(id)
                    && new ItemStack(i).getHoverName().getString().toLowerCase(Locale.ROOT).contains(q);
        }).toList();
    }

    @Override
    protected void init() {
        left = (width - W) / 2;
        top = (height - H) / 2;
        for (int i = 0; i < TABS.length; i++) {
            int n = i;
            button(TABS[i], 5 + i * 65, 5, 64, () -> { tab = n; rebuildWidgets(); });
        }
        if (tab < 2) picker();
        if (tab == 2) {
            EditBox ch = box(State.save.twitch, 10, 52, 150);
            button("Connect Twitch", 170, 51, 100, () -> {
                State.save.twitch = ch.getValue(); State.store(); Twitch.connect(ch.getValue());
            });
            button("Disconnect", 275, 51, 80, Twitch::disconnect);
        }
        if (tab == 3) button("Open schematics (donut.build)", 10, H - 28, 180,
                () -> ConfirmLinkScreen.confirmLinkNow(this, "https://donut.build/schematics"));
        if (tab == 4) for (Theme t : Theme.values()) {
            button(t.label, 10, 34 + t.ordinal() * 24, 120, () -> {
                State.save.theme = t.ordinal(); State.store(); rebuildWidgets();
            });
        }
        if (tab == 5) {
            button("Overlay: " + POSITIONS[Math.floorMod(State.save.position, 4)], 10, 34, 180, () -> {
                State.save.position = (State.save.position + 1) % 4; State.store(); rebuildWidgets();
            });
            button("Clear money history", 10, 58, 180, () -> { State.save.history.clear(); State.store(); });
        }
    }

    private void picker() {
        if (tab == 1) button("Next refund (" + State.save.refunds.size() + ")", 245, 152, 135, this::refund);
        List<Item> list = matches();
        int pages = Math.max(1, (list.size() + ROWS - 1) / ROWS);
        page = Math.floorMod(page, pages);
        EditBox s = box(search, 10, 30, 150);
        button("Search", 165, 29, 55, () -> { search = s.getValue(); page = 0; rebuildWidgets(); });
        for (int r = 0; r < ROWS && page * ROWS + r < list.size(); r++) {
            Item item = list.get(page * ROWS + r);
            String name = new ItemStack(item).getHoverName().getString();
            button((item == selected ? "> " : "") + font.plainSubstrByWidth(name, 170), 30, 52 + r * 20, 190,
                    () -> { selected = item; rebuildWidgets(); });
        }
        button("<", 30, 156, 40, () -> { page--; rebuildWidgets(); });
        button(">", 180, 156, 40, () -> { page++; rebuildWidgets(); });
        box(qty, 300, 52, 80).setResponder(v -> qty = v);
        box(minutes, 300, 76, 80).setResponder(v -> minutes = v);
        button(tab == 1 ? "Start auction" : "Start giveaway", 245, 104, 135, this::start);
        button("End now", 245, 128, 135, State::finish);
        if (tab == 0) button("Overlay: " + POSITIONS[Math.floorMod(State.save.position, 4)], 245, 152, 135, () -> {
            State.save.position = (State.save.position + 1) % 4; State.store(); rebuildWidgets();
        });
    }

    /** Fills in the chat box. You press Enter, so no money moves by itself. */
    private void refund() {
        State.save.refunds.entrySet().stream().findFirst().ifPresent(e -> {
            String sum = java.math.BigDecimal.valueOf(e.getValue())
                    .setScale(2, java.math.RoundingMode.DOWN).stripTrailingZeros().toPlainString();
            minecraft.setScreen(new ChatScreen("/pay " + e.getKey() + " " + sum, false));
        });
    }

    private void start() {
        if (selected == null || State.running()) return;
        try {
            int count = Integer.parseInt(qty.trim());
            double mins = Double.parseDouble(minutes.trim());
            if (count < 1 || !(mins > 0 && mins <= 1440)) return;
            State.start(new ItemStack(selected), count, (int) Math.max(1, mins * 60), tab == 1);
            minecraft.setScreen(null);
        } catch (NumberFormatException ignored) { }
    }

    private void text(GuiGraphics g, String s, int x, int y) {
        g.drawString(font, s, left + x, top + y, 0xFFFFFFFF);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        Theme t = Theme.current();
        g.fill(left, top, left + W, top + H, 0xE8000000 | t.panel);
        g.fill(left, top + 25, left + W, top + 26, 0xFF000000 | t.accent);
        t.effects(g, left, top + 26, W, H - 26);
        super.render(g, mouseX, mouseY, delta);
        g.fill(left + 5 + tab * 65, top + 23, left + 69 + tab * 65, top + 25, 0xFF000000 | t.accent);

        if (tab < 2) {
            List<Item> list = matches();
            for (int r = 0; r < ROWS && page * ROWS + r < list.size(); r++)
                g.renderItem(new ItemStack(list.get(page * ROWS + r)), left + 10, top + 53 + r * 20);
            text(g, "Quantity", 245, 56);
            text(g, "Minutes", 245, 80);
            if (State.running()) text(g, "An event is already running", 10, 185);
            if (tab == 0) {
                text(g, "Players type !join. Viewers type !join TheirName", 10, 200);
                text(g, "Hand the prize to the winner yourself.", 10, 212);
            } else {
                text(g, "Players /pay you. Highest total wins.", 10, 200);
                text(g, "Refund everyone else with the button.", 10, 212);
            }
        }
        if (tab == 2) {
            text(g, "Your Twitch channel name", 10, 40);
            text(g, Twitch.status, 10, 76);
        }
        if (tab == 3) {
            double p = State.today();
            text(g, "Today: " + (p < 0 ? "-$" : "+$") + State.money(Math.abs(p)) + " (from /pay messages)", 10, 34);
            int n = State.save.history.size();
            for (int i = 0; i < Math.min(12, n); i++) {
                State.Tx x = State.save.history.get(n - 1 - i);
                text(g, x.date + " " + x.time + "  " + (x.amount < 0 ? "Paid " : "From ") + x.player
                        + "  $" + State.money(Math.abs(x.amount)), 10, 50 + i * 12);
            }
        }
        if (tab == 4) text(g, "Current: " + t.label, 145, 39);
        if (tab == 5) text(g, "Keys: Options > Controls > Key Binds > Donut Host", 10, 90);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
