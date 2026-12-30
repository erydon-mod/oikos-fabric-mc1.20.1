package com.oliver.oikos.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.oliver.oikos.BlindBlock;
import com.oliver.oikos.Oikos;
import com.oliver.oikos.SwitchData;
import com.oliver.oikos.SwitchItem;
import com.oliver.oikos.SwitchLights;
import com.oliver.oikos.SwitchLights.Family;
import com.oliver.oikos.SwitchNetwork;
import com.oliver.oikos.SwitchRack;
import com.oliver.oikos.SwitchSlots;
import com.oliver.oikos.SwitchSurvey;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static com.oliver.oikos.client.LightingControl.radius;

/** Only a full inventory prompts for a slot. The server owns both stacks and the light links. */
public final class SwitchScreen extends Screen {
    private static final int GOLD = 0xffefc685,
            INK = 0xfff3ebda,
            DIM = 0xffbbb7a9,
            EDGE = 0xff665a45,
            MUTED = 0xff49463b,
            BASE = 0xff1e211f,
            WELL = 0xff131715,
            ACTIVE = 0xff463929,
            MINT = 0xff96dad1;
    private static final String[] STYLES = {"georgian", "gothic", "modern"};
    private static final Identifier[] ICONS =
            java.util.Arrays.stream(STYLES)
                    .map(n -> new Identifier(Oikos.MOD_ID, "textures/gui/" + n + "_switch.png"))
                    .toArray(Identifier[]::new);

    private record Lamp(BlockPos key, BlockPos body, boolean linked) {}

    private record Hit(int left, int top, int width, int height, Runnable action) {
        boolean contains(double x, double y) {
            return x >= left && y >= top && x < left + width && y < top + height;
        }
    }

    private final int id, slot;
    private final BlockPos origin;
    private final List<Lamp> lamps;
    private final Map<BlockPos, Family> families = new HashMap<>();
    private final List<Family> filters = new ArrayList<>();
    private Family filter = Family.ALL;
    private boolean filtering;
    private int choice;
    private final Map<BlockPos, Lamp> byKey = new HashMap<>();
    private final Set<BlockPos> linked = new LinkedHashSet<>();
    private final List<Hit> hits = new ArrayList<>();
    private final ClientWorld world;
    private final SwitchRoom room;
    private TextFieldWidget name;
    private String input;
    private int style, scroll, clock, noticeUntil, refreshAt;
    private float angle;
    private boolean plan, inventory, waiting, dragging, rotating;
    private boolean choosing, dimming;
    private int dimmerX, dimmerWidth;
    private int chosen = SwitchSlots.AUTO;
    private ItemStack selection = ItemStack.EMPTY;
    private int left,
            right,
            top,
            bottom,
            split,
            mid,
            bar,
            gap,
            listStart,
            listEnd,
            rowHeight,
            sliderX,
            sliderWidth;
    private int mx, my;
    private String notice, tip;
    private BlockPos hover;
    private DrawContext dc;

    private static Text tr(String key, Object... args) {
        return Text.translatable("oikos.switch." + key, args);
    }

    private static String label(String key, Object... args) {
        return tr(key, args).getString();
    }

    public static void register() {
        LightingControl.load();
        var key =
                KeyBindingHelper.registerKeyBinding(
                        new KeyBinding(
                                "key.oikos.switches",
                                InputUtil.Type.KEYSYM,
                                GLFW.GLFW_KEY_J,
                                "key.categories.oikos"));
        ClientTickEvents.END_CLIENT_TICK.register(
                mc -> {
                    while (key.wasPressed()) {
                        if (mc.player == null
                                || mc.currentScreen != null
                                || !ClientPlayNetworking.canSend(SwitchNetwork.OPEN)) continue;
                        if (mc.player.isCreative()) request(SwitchNetwork.CREATE);
                        else {
                            int first = firstSwitch(mc);
                            if (first >= 0) request(first);
                            else mc.player.sendMessage(tr("hold"), true);
                        }
                    }
                });
        ClientPlayNetworking.registerGlobalReceiver(
                SwitchNetwork.OPEN,
                (mc, handler, buf, sender) -> {
                    int id = buf.readInt(), slot = buf.readByte();
                    var origin = buf.readBlockPos();
                    int style = buf.readUnsignedByte();
                    String name = buf.readString(SwitchData.MAX_NAME);
                    int size = buf.readVarInt();
                    if (style >= STYLES.length
                            || size < 0
                            || size > SwitchSurvey.MAX_FOUND + SwitchData.MAX_LIGHTS) return;
                    var lamps = new ArrayList<Lamp>();
                    for (int i = 0; i < size; i++)
                        lamps.add(
                                new Lamp(
                                        buf.readBlockPos(), buf.readBlockPos(), buf.readBoolean()));
                    mc.execute(
                            () -> {
                                if (mc.world != null
                                        && mc.player != null
                                        && mc.getNetworkHandler() == handler)
                                    mc.setScreen(
                                            new SwitchScreen(
                                                    mc, id, slot, origin, style, name, lamps));
                            });
                });
        ClientPlayNetworking.registerGlobalReceiver(
                SwitchNetwork.RESULT,
                (mc, handler, buf, sender) -> {
                    int id = buf.readInt();
                    var result = buf.readEnumConstant(SwitchNetwork.Result.class);
                    int dest = buf.isReadable() ? buf.readByte() : SwitchSlots.AUTO;
                    mc.execute(
                            () -> {
                                if (mc.currentScreen instanceof SwitchScreen screen
                                        && screen.id == id) screen.receive(result, dest);
                            });
                });
    }

    private static int firstSwitch(MinecraftClient mc) {
        var slots = items(mc);
        return slots.isEmpty() ? -1 : slots.get(0);
    }

    private static void request(int slot) {
        var buf = PacketByteBufs.create();
        buf.writeByte(slot);
        ClientPlayNetworking.send(SwitchNetwork.OPEN, buf);
    }

    private SwitchScreen(
            MinecraftClient mc,
            int id,
            int slot,
            BlockPos origin,
            int style,
            String input,
            List<Lamp> lamps) {
        super(tr("title"));
        this.world = mc.world;
        this.id = id;
        this.slot = slot;
        this.origin = origin;
        this.style = style;
        this.input = input;
        this.lamps = lamps;
        for (var lamp : lamps) {
            byKey.put(lamp.key, lamp);
            if (world.isChunkLoaded(lamp.body))
                families.put(lamp.key, SwitchLights.family(world.getBlockState(lamp.body)));
            if (lamp.linked) linked.add(lamp.key);
        }
        for (var type : Family.values()) {
            if (type == Family.ALL || families.values().stream().anyMatch(type::includes))
                filters.add(type);
        }
        this.room = new SwitchRoom(world, origin, lamps.stream().map(Lamp::body).toList());
        this.angle = 213 - 90 * Math.round(mc.player.getYaw() / 90);
    }

    @Override
    protected void init() {
        gap = MathHelper.clamp(width / 64, 5, 13);
        left = Math.max(gap, (width - 798) / 2);
        right = width - left;
        top = Math.max(gap, (height - 466) / 2);
        bottom = height - top;
        split = right - MathHelper.clamp((right - left) * 31 / 100, 121, 238);
        mid = top + MathHelper.clamp((bottom - top) / 10, 21, 36);
        bar = bottom - MathHelper.clamp((bottom - top) / 15, 15, 24);
        rowHeight = MathHelper.clamp((bar - mid) / 11, 14, 22);
        int pad = gap + 2;
        name =
                new TextFieldWidget(
                        textRenderer,
                        split + pad + 5,
                        mid + pad + 16,
                        right - split - 2 * pad - 9,
                        12,
                        tr("name"));
        name.setMaxLength(SwitchData.MAX_NAME);
        name.setDrawsBackground(false);
        name.setEditableColor(INK);
        name.setPlaceholder(tr("placeholder"));
        name.setText(input);
        name.setChangedListener(value -> input = value);
        addDrawableChild(name);
    }

    private boolean inRange(Lamp lamp) {
        long x = lamp.body.getX() - origin.getX(), z = lamp.body.getZ() - origin.getZ();
        return x * x + z * z <= radius * radius && room.available(lamp.body);
    }

    private void link(BlockPos key) {
        if (linked.remove(key)) return;
        if (linked.size() >= SwitchData.MAX_LIGHTS) {
            message(label("limit", SwitchData.MAX_LIGHTS));
            return;
        }
        linked.add(key);
        scroll = Math.max(0, linked.size() - Math.max(1, (listEnd - listStart) / rowHeight));
    }

    private void submit(boolean save) {
        if (waiting || linked.isEmpty() || save && !SwitchData.validName(input)) return;
        var packet = PacketByteBufs.create();
        packet.writeInt(id);
        packet.writeBoolean(save);
        packet.writeByte(style);
        packet.writeString(input, SwitchData.MAX_NAME);
        packet.writeByte(linked.size());
        for (var pos : linked) packet.writeBlockPos(pos);
        if (choosing && save && chosen != SwitchSlots.AUTO && !selection.isEmpty()) {
            packet.writeByte(chosen);
            packet.writeInt(SwitchSlots.preview(selection));
        }
        waiting = true;
        ClientPlayNetworking.send(SwitchNetwork.APPLY, packet);
    }

    private boolean saved;
    private int savedSlot = SwitchSlots.AUTO;

    private void receive(SwitchNetwork.Result result, int dest) {
        waiting = false;
        boolean retry = choosing;
        choosing = false;
        switch (result) {
            case SAVED -> {
                if (slot == SwitchNetwork.PLACED) {
                    client.player.sendMessage(tr("updated"), true);
                    close();
                    return;
                }
                saved = true;
                savedSlot = dest;
                inventory = true;
                scroll = 0;
                noticeUntil = 0;
                hits.clear();
            }
            case TESTED -> refreshAt = clock + 3;
            case FULL -> {
                if (slot == SwitchNetwork.CREATE) {
                    choosing = true;
                    dragging = rotating = false;
                    setFocused(null);
                    name.setFocused(false);
                    name.visible = false;
                    hits.clear();
                    choose(SwitchSlots.AUTO);
                    if (retry) message(label("changed"));
                } else message(label("full"));
            }
            case INVALID -> message(label("invalid"));
            case UNAVAILABLE -> message(label("unavailable"));
        }
    }

    private void message(String text) {
        notice = text;
        noticeUntil = clock + 72;
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    public void removed() {
        LightingControl.save();
        room.close();
    }

    @Override
    public void tick() {
        if (client.world != world || client.player == null || !client.player.isAlive()) {
            close();
            return;
        }
        clock++;
        name.tick();
        if (clock == refreshAt || clock % 5 == 0) room.refresh();
    }

    private boolean over(int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private void fill(int x, int y, int w, int h, int color) {
        if (w > 0 && h > 0) dc.fill(x, y, x + w, y + h, color);
    }

    private void border(int x, int y, int w, int h, int col) {
        dc.drawBorder(x, y, w, h, col);
    }

    private void text(String msg, int x, int y, int color) {
        dc.drawText(textRenderer, msg, x, y, color, false);
    }

    private String fit(String s, int w) {
        if (textRenderer.getWidth(s) <= w) return s;
        return textRenderer.trimToWidth(s, Math.max(0, w - textRenderer.getWidth("…"))) + "…";
    }

    private void centre(String s, int x, int y, int w, int h, int color) {
        s = fit(s, w - 4);
        text(s, x + (w - textRenderer.getWidth(s)) / 2, y + (h - 8) / 2, color);
    }

    private void rightText(String s, int x, int y, int color) {
        text(s, x - textRenderer.getWidth(s), y, color);
    }

    private void hit(int x, int y, int w, int h, Runnable fn) {
        hits.add(new Hit(x, y, w, h, fn));
    }

    private void button(String s, int x, int y, int w, int h, boolean active, Runnable fn) {
        boolean enabled = fn != null && !waiting, over = enabled && over(x, y, w, h);
        fill(x, y, w, h, active ? ACTIVE : over ? 0xff3b3930 : WELL);
        border(x, y, w, h, over || active ? GOLD : enabled ? EDGE : MUTED);
        centre(s, x, y, w, h, !enabled ? MUTED : active || over ? GOLD : INK);
        if (enabled) hit(x, y, w, h, fn);
    }

    private void gold(String s, int x, int y, int w, int h, Runnable fn) {
        boolean live = fn != null && !waiting;
        fill(x, y, w, h, live ? (over(x, y, w, h) ? 0xffffdb9b : GOLD) : MUTED);
        border(x, y, w, h, live ? 0xffffdfaa : EDGE);
        centre(s, x, y, w, h, live ? 0xff231c12 : DIM);
        if (live) hit(x, y, w, h, fn);
    }

    private void icon(int i, int x, int y, int size) {
        RenderSystem.enableBlend();
        dc.drawTexture(ICONS[i], x, y, 0, 0, size, size, size, size);
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        this.dc = ctx;
        mx = mouseX;
        my = mouseY;
        hits.clear();
        tip = null;
        hover = null;
        fill(0, 0, width, height, 0x98090705);
        if (choosing) {
            drawSlots();
            return;
        }
        fill(left, top, right - left, bottom - top, BASE);
        fill(left, top, right - left, mid - top, 0xff292925);
        dc.fillGradient(left, mid, split, bar, 0xff222b2d, 0xff172021);
        fill(split, mid, right - split, bar - mid, 0xff232421);
        border(left, top, right - left, bottom - top, 0xff95805f);
        fill(left, mid, right - left, 1, EDGE);
        fill(split, mid, 1, bar - mid, EDGE);
        fill(left, bar, right - left, 1, EDGE);
        int titleY = (top + mid - 8) / 2;
        int star = left + gap + 4;
        diamond(star, titleY + 3, 3, GOLD);
        fill(star, titleY - 2, 1, 11, GOLD);
        fill(star - 5, titleY + 3, 11, 1, GOLD);
        fill(star, titleY + 3, 1, 1, INK);
        text("OIKOS", star + 10, titleY, GOLD);
        int tx = star + 10 + textRenderer.getWidth("OIKOS") + gap;
        fill(tx, titleY - 2, 1, 13, EDGE);
        int bw = Math.min(96, textRenderer.getWidth(label("inventory")) + 13);
        int bx = right - gap - 21 - bw;
        text(fit(label("title"), bx - tx - 11), tx + gap, titleY, INK);
        button(
                label(saved ? "close" : "inventory"),
                bx,
                titleY - 4,
                bw,
                16,
                inventory,
                () -> {
                    if (saved) {
                        close();
                        return;
                    }
                    inventory = !inventory;
                    scroll = 0;
                });
        button("×", right - gap - 15, titleY - 4, 15, 16, false, this::close);
        name.visible = !inventory;
        if (inventory) drawInventory();
        else drawEditor();
        drawMap();
        if (!inventory) super.render(ctx, mouseX, mouseY, delta);
        String footer = inventory ? label("item_hint") : label("light_hint");
        int yy = bar + (bottom - bar - 8) / 2;
        text(fit(footer, split - left - gap * 2), left + gap, yy, DIM);
        int lx = left + gap + textRenderer.getWidth(footer) + 2 * gap;
        var captions = List.of(label("available"), label("selected"), label("you"));
        if (!inventory
                && lx + captions.stream().mapToInt(textRenderer::getWidth).sum() + 60 < split) {
            int i = 0;
            for (var l : captions) {
                int c = i == 0 ? INK : i == 1 ? GOLD : MINT;
                if (i == 2) diamond(lx + 3, yy + 3, 3, c);
                else {
                    disc(lx + 3, yy + 3, 3, c);
                    if (i == 0) disc(lx + 3, yy + 3, 2, BASE);
                }
                text(l, lx + 10, yy, DIM);
                lx += textRenderer.getWidth(l) + 20;
                i++;
            }
        }
        rightText("Esc  " + label("close"), right - gap, yy, DIM);
        if (noticeUntil > clock) tip = notice;
        if (tip != null) {
            ctx.getMatrices().push();
            ctx.getMatrices().translate(0, 0, 250);
            ctx.drawTooltip(textRenderer, Text.literal(tip), mouseX, mouseY);
            ctx.getMatrices().pop();
        }
        dc = null;
    }

    private String title(BlockPos pos) {
        if (!world.isChunkLoaded(pos)) return label("missing");
        var state = world.getBlockState(pos);
        return SwitchLights.candidate(state)
                ? state.getBlock().getName().getString()
                : label("missing");
    }

    private int rows(int n) {
        int rows = Math.max(1, (listEnd - listStart) / rowHeight);
        scroll = MathHelper.clamp(scroll, 0, Math.max(0, n - rows));
        if (n > rows) {
            int length = listEnd - listStart;
            fill(right - 5, listStart, 1, length, MUTED);
            fill(
                    right - 5,
                    listStart + length * scroll / n,
                    1,
                    Math.max(3, length * rows / n),
                    GOLD);
        }
        return rows;
    }

    private void drawEditor() {
        int x = split + gap + 2, w = right - x - gap - 2, y = mid + gap + 2;
        text(label("name"), x, y, DIM);
        fill(x, y + 11, w, 18, WELL);
        border(x, y + 11, w, 18, name.isFocused() ? GOLD : EDGE);
        y += 31 + gap;
        int sw = (w - 6) / 3;
        boolean compact = sw < 49 || bar - mid < 235;
        String design = label("design");
        text(fit(compact ? design + " · " + label(STYLES[style]) : design, w), x, y, DIM);
        int iconSize = Math.min(sw - 3, MathHelper.clamp((bar - mid) / 7, 16, 42));
        int ph = iconSize + (compact ? 2 : 14);
        y += 11;
        for (int i = 0; i < 3; i++) {
            int dx = x + i * (sw + 3), n = i;
            boolean focus = style == i, hot = over(dx, y, sw, ph);
            fill(dx, y, sw, ph, focus ? ACTIVE : WELL);
            border(dx, y, sw, ph, focus || hot ? GOLD : MUTED);
            icon(i, dx + (sw - iconSize) / 2, y + 1, iconSize);
            String styleName = label(STYLES[i]);
            if (!compact) centre(styleName, dx, y + iconSize, sw, 13, focus ? GOLD : DIM);
            if (slot != SwitchNetwork.PLACED) hit(dx, y, sw, ph, () -> style = n);
            if (hot)
                tip =
                        slot == SwitchNetwork.PLACED
                                ? label("locked")
                                : Oikos.SWITCHES.get(i).getName().getString();
        }
        y += ph + gap;
        String clear = label("clear");
        int clearWidth = textRenderer.getWidth(clear);
        text(fit(label("links") + "  " + linked.size(), w - clearWidth - 4), x, y, GOLD);
        rightText(clear, x + w, y, linked.isEmpty() ? MUTED : DIM);
        hit(x + w - clearWidth - 2, y - 2, clearWidth + 4, 13, () -> linked.clear());
        int bh = MathHelper.clamp((bar - mid) / 11, 16, 24),
                saveY = bar - gap - bh - 1,
                testY = saveY - bh - 3;
        listStart = y + 12;
        listEnd = testY - 3;
        fill(x, listStart, w, 1, MUTED);
        int rows = rows(linked.size());
        if (linked.isEmpty()) {
            dc.drawTextWrapped(textRenderer, tr("choose"), x, listStart + 4, w, DIM);
        } else {
            int at = 0;
            for (var key : linked) {
                int index = at++ - scroll;
                if (index < 0 || index >= rows) continue;
                var lamp = byKey.get(key);
                if (lamp == null) continue;
                int oy = listStart + index * rowHeight;
                boolean onScreen = inRange(lamp) && matches(lamp);
                String title = title(lamp.body);
                if (over(x, oy, w, rowHeight)) {
                    fill(x, oy + 1, w, rowHeight - 1, ACTIVE);
                    hover = key;
                    tip = label("unlink", title) + (onScreen ? "" :
                            " · " + label(inRange(lamp) ? "filtered" : "out"));
                }
                int ty = oy + (rowHeight - 8) / 2;
                text(onScreen ? "◆" : "○", x + 1, ty, onScreen ? GOLD : DIM);
                text(fit(title, w - 24), x + 12, ty, onScreen ? INK : DIM);
                rightText("×", x + w - 2, ty, DIM);
                hit(x, oy, w, rowHeight, () -> link(key));
                fill(x, oy + rowHeight, w, 1, MUTED);
            }
        }
        SwitchLights.Power lights = null, blinds = null;
        for (var key : linked) {
            var state = room.power(byKey.get(key).body);
            if (state == SwitchLights.Power.MISSING) continue;
            if (state.blind()) {
                blinds = blinds == null || blinds == state ? state : SwitchLights.Power.CLOSED;
            } else if (lights == null || !state.on()) lights = state;
        }
        var status = lights != null ? lights : blinds != null ? blinds : SwitchLights.Power.OFF;
        var caption = label(status.name().toLowerCase(java.util.Locale.ROOT));
        text(fit(label("test"), w - 30 - textRenderer.getWidth(caption)), x,
                testY + (bh - 8) / 2, linked.isEmpty() ? MUTED : INK);
        rightText(
                caption,
                x + w - 24,
                testY + (bh - 8) / 2,
                linked.isEmpty() ? MUTED : GOLD);
        int toggleY = testY + (bh - 10) / 2;
        fill(x + w - 20, toggleY, 20, 10, status.on() ? 0xffbf8f4d : MUTED);
        int thumb = status == SwitchLights.Power.TILTED ? 14 : status.on() ? 9 : 18;
        fill(x + w - thumb, toggleY + 2, 7, 6, status.on() ? INK : DIM);
        if (over(x, testY, w, bh)) tip = label("test_hint");
        hit(x, testY, w, bh, () -> submit(false));
        boolean create =
                slot == SwitchNetwork.CREATE || (slot >= 0 && SwitchData.read(stack(slot)) == null);
        gold(
                label(create ? "add" : "save"),
                x,
                saveY,
                w,
                bh,
                !linked.isEmpty() && SwitchData.validName(input) ? () -> submit(true) : null);
    }

    private static List<Integer> items(MinecraftClient mc) {
        var slots = new ArrayList<Integer>();
        int extras = ClientSwitchRack.extraSlots();
        var inventory = mc.player.getInventory();
        for (int i = 0; i < 36 + extras; i++) {
            int slot = SwitchSlots.slotAt(i, extras);
            if (ClientSwitchRack.stack(inventory, slot).getItem() instanceof SwitchItem)
                slots.add(slot);
        }
        if (inventory.getStack(40).getItem() instanceof SwitchItem) slots.add(40);
        return slots;
    }

    private ItemStack stack(int slot) {
        return ClientSwitchRack.stack(client.player.getInventory(), slot);
    }

    private void choose(int slot) {
        chosen = slot;
        selection = slot == SwitchSlots.AUTO ? ItemStack.EMPTY : stack(slot).copy();
        noticeUntil = 0;
    }

    private void cancelChoice() {
        if (waiting) return;
        choosing = false;
        choose(SwitchSlots.AUTO);
        hits.clear();
    }

    private void confirmSlot() {
        if (!choosing || waiting || chosen == SwitchSlots.AUTO) return;
        if (!ItemStack.areEqual(selection, stack(chosen))) {
            choose(SwitchSlots.AUTO);
            message(label("changed"));
            return;
        }
        submit(true);
    }

    /**
     * Keep the draft and room intact behind the picker. List logical hotbar slots in order even
     * while Lithotheca is returning the held item.
     */
    private void drawSlots() {
        int extras = ClientSwitchRack.extraSlots();
        int extraRows = (extras + 8) / 9;
        int rows = 4 + extraRows;
        int cell = MathHelper.clamp(Math.min((height - 112) / rows, (width - 102) / 9), 19, 28);
        int w = Math.min(width - 12, 9 * cell + 112);
        int h = 98 + rows * cell + (extras == 0 ? 5 : 10);
        int x = (width - w) / 2, y = (height - h) / 2;
        int grid = x + w - 9 * cell - 8;
        fill(x, y, w, h, BASE);
        fill(x, y, w, 31, 0xff292925);
        border(x, y, w, h, EDGE);
        icon(style, x + 5, y + 2, 27);
        text(label("full"), x + 36, y + 6, GOLD);
        text(fit(input, w - 46), x + 36, y + 17, INK);
        int rowY = y + 37;
        ItemStack hovered = ItemStack.EMPTY;
        for (int group = 0; group < 3; group++) {
            int count = group == 0 ? 9 : group == 1 ? extras : 27;
            if (count == 0) continue;
            int first = group == 0 ? 0 : group == 1 ? SwitchRack.FIRST_EXTRA : 9;
            String title = group == 1 ? "Lithotheca" : label(group == 0 ? "hotbar" : "inventory");
            text(fit(title, grid - x - 12), x + 8, rowY + (cell - 9) / 2, DIM);
            for (int i = 0; i < count; i++) {
                int index = first + i;
                var item = stack(index);
                int sx = grid + i % 9 * cell, sy = rowY + i / 9 * cell;
                boolean focus = index == chosen;
                boolean hot = over(sx, sy, cell - 1, cell - 1);
                fill(sx, sy, cell - 1, cell - 1, focus ? ACTIVE : hot ? 0xff3b3930 : WELL);
                border(sx, sy, cell - 1, cell - 1, focus ? GOLD : hot ? MINT : MUTED);
                int pad = (cell - 17) / 2;
                dc.drawItem(item, sx + pad, sy + pad);
                dc.drawItemInSlot(textRenderer, item, sx + pad, sy + pad);
                hit(sx, sy, cell - 1, cell - 1, () -> choose(index));
                if (hot) hovered = item;
            }
            rowY += (count + 8) / 9 * cell + 5;
        }
        int foot = y + h - 56;
        fill(x + 8, foot, w - 16, 1, EDGE);
        boolean ready = chosen != SwitchSlots.AUTO;
        if (ready && !selection.isEmpty()) {
            text(
                    fit(selection.getCount() + " × " + selection.getName().getString(), w - 16),
                    x + 8,
                    foot + 5,
                    GOLD);
            text(fit(label("drop_hint"), w - 16), x + 8, foot + 16, INK);
        } else {
            String hint = clock < noticeUntil ? notice : label(ready ? "use_empty" : "pick_slot");
            centre(hint, x + 5, foot, w - 10, 28, INK);
        }
        int bw = (w - 20) / 2;
        button(label("back"), x + 8, foot + 29, bw, 19, false, this::cancelChoice);
        gold(
                label(ready && selection.isEmpty() ? "save" : "drop_save"),
                x + w - 8 - bw,
                foot + 29,
                bw,
                19,
                ready ? this::confirmSlot : null);
        if (!hovered.isEmpty()) dc.drawItemTooltip(textRenderer, hovered, mx, my);
    }

    private static String location(int slot) {
        if (slot == 40) return label("offhand");
        if (slot >= SwitchRack.FIRST_EXTRA)
            return "Lithotheca " + (slot - SwitchRack.FIRST_EXTRA + 1);
        if (slot < 9) return label("hotbar") + " " + (slot + 1);
        return label("backpack", slot / 9, slot % 9 + 1);
    }

    private static boolean needsSwap(int index) {
        return (index >= 9 && index < 36) || index == 40;
    }

    private String holdHint(int index) {
        if (!needsSwap(index)) return label("equip_hint");
        var pack = client.player.getInventory();
        int target = SwitchSlots.hotbarTarget(pack.selectedSlot, pack::getStack);
        if (target < 0) return label("changed");
        return label(pack.getStack(target).isEmpty() ? "move_hint" : "swap_hint", location(target));
    }

    private void hold(int index) {
        if (waiting || !inventory || !(stack(index).getItem() instanceof SwitchItem)) return;
        var player = client.player;
        var pack = player.getInventory();
        int target = index;
        if (needsSwap(index)) {
            // Use the same swap as pressing a number key over an inventory
            // slot. Both stacks retain their NBT and neither needs free space.
            var handler = player.playerScreenHandler;
            int source = handler.getSlotIndex(pack, index).orElse(-1);
            target = SwitchSlots.hotbarTarget(pack.selectedSlot, pack::getStack);
            if (player.currentScreenHandler != handler
                    || source < 0
                    || target < 0
                    || client.interactionManager == null) {
                message(label("changed"));
                return;
            }
            var expected = pack.getStack(index).copy();
            client.interactionManager.clickSlot(
                    handler.syncId, source, target, SlotActionType.SWAP, player);
            if (!ItemStack.areEqual(expected, pack.getStack(target))) {
                message(label("changed"));
                return;
            }
        }
        if (ClientSwitchRack.select(client, target)) close();
        else message(label("changed"));
    }

    private void drawInventory() {
        int x = split + gap + 2, w = right - x - gap - 2, y = mid + gap + 3;
        var slots = items(client);
        // Several switches can have exactly the same name, design and links.
        // Only the server knows where this particular one was saved.
        if (savedSlot >= 0 && slots.remove(Integer.valueOf(savedSlot))) slots.add(0, savedSlot);
        text(fit(label("inventory") + "  " + slots.size(), w), x, y, INK);
        y += 16;
        if (saved) {
            text(fit(label(slot == SwitchNetwork.CREATE ? "saved" : "updated"), w), x, y, MINT);
            y += 16;
        }
        listStart = y;
        listEnd = bar - gap - (saved ? 26 : 47);
        int row = 46;
        int n = Math.max(1, (listEnd - listStart) / row);
        scroll = MathHelper.clamp(scroll, 0, Math.max(0, slots.size() - n));
        if (slots.isEmpty()) dc.drawTextWrapped(textRenderer, tr("empty"), x, y, w, DIM);
        String action = label("equip");
        int bw = Math.min(w / 3, Math.max(34, textRenderer.getWidth(action) + 10));
        int bx = x + w - 5 - bw;
        for (int i = scroll; i < Math.min(slots.size(), scroll + n); i++) {
            int j = slots.get(i);
            var stack = stack(j);
            var data = SwitchData.read(stack);
            int design = Oikos.SWITCHES.indexOf(((SwitchItem) stack.getItem()).getBlock());
            int by = y + 14;
            boolean equip = over(bx, by, bw, 16);
            boolean hot = !equip && over(x, y, w, row - 3);
            boolean current = j == (saved ? savedSlot : slot);
            fill(x, y, w, row - 3, current || hot ? ACTIVE : WELL);
            border(x, y, w, row - 3, current ? GOLD : hot ? EDGE : MUTED);
            int tx = x + 6;
            if (w >= 158) {
                icon(design, x + 2, y + 5, 32);
                tx = x + 36;
            }
            int tw = bx - tx - 3;
            String title = stack.getName().getString();
            String where = location(j);
            int full = w + x - tx - 4;
            text(fit(title, full), tx, y + 4, INK);
            text(
                    fit(
                            label(STYLES[design])
                                    + (data == null ? "" : " · " + data.lights().size()),
                            tw),
                    tx,
                    y + 17,
                    DIM);
            text(fit(where, full), tx, y + 31, current ? GOLD : MINT);
            if (hot) tip = title + " · " + where;
            if (equip) tip = holdHint(j);
            hit(x, y, w, row - 3, () -> request(j));
            Runnable take =
                    () -> {
                        if (ItemStack.areEqual(stack, stack(j))) hold(j);
                        else message(label("changed"));
                    };
            if (current) gold(action, bx, by, bw, 16, take);
            else button(action, bx, by, bw, 16, false, take);
            y += row;
        }
        if (slots.size() > n) {
            int length = listEnd - listStart;
            fill(right - 5, listStart, 1, length, MUTED);
            fill(
                    right - 5,
                    listStart + length * scroll / slots.size(),
                    1,
                    length * n / slots.size(),
                    GOLD);
        }
        if (!saved)
            button(
                    label("back"),
                    x,
                    bar - gap - 42,
                    w,
                    18,
                    false,
                    () -> {
                        inventory = false;
                        scroll = 0;
                    });
        if (client.player.isCreative())
            gold(label("new"), x, bar - gap - 21, w, 21, () -> request(SwitchNetwork.CREATE));
        else button(label("close"), x, bar - gap - 21, w, 21, false, this::close);
    }

    private void dim(double x) {
        PictureLighting.intensity = LightingControl.fromTrack((x - dimmerX) / dimmerWidth);
    }

    private void drawBrightness(int x, int y, int width) {
        int leftWidth = Math.min(width / 3, textRenderer.getWidth(label("brightness")) + 9);
        text(fit(label("brightness"), leftWidth - 4), x, y + 4, INK);
        dimmerX = x + leftWidth;
        dimmerWidth = Math.max(10, width - leftWidth - 57);
        int handle = dimmerX + Math.round(dimmerWidth * (PictureLighting.intensity - LightingControl.MIN)
                / (float) (LightingControl.MAX - LightingControl.MIN));
        fill(dimmerX, y + 7, dimmerWidth, 2, MUTED);
        fill(dimmerX, y + 7, handle - dimmerX, 2, GOLD);
        diamond(handle, y + 8, 4, GOLD);
        rightText(PictureLighting.intensity + "%", x + width - 20, y + 4, GOLD);
        if (over(x, y, width, 16)) tip = label("brightness_hint");
        hit(dimmerX - 4, y, dimmerWidth + 8, 16, () -> {
            dimming = true;
            dim(mx);
        });
        button("↺", x + width - 16, y, 16, 16, false, () -> PictureLighting.intensity = 100);
    }

    private boolean matches(Lamp lamp) {
        return filter.includes(families.getOrDefault(lamp.key, Family.ALL));
    }

    private static String caption(Family type) {
        return label("filter." + type.name().toLowerCase(java.util.Locale.ROOT));
    }

    private void selectFilter(int index) {
        filter = filters.get(index);
        filtering = false;
    }

    private void drawFilters(int x, int y, int width) {
        // Eat the click which dismisses the menu, even over a pin or the name field.
        tip = null;
        hits.clear();
        hit(0, 0, this.width, height, () -> filtering = false);
        int step = Math.min(17, (bottom - y - 2) / filters.size());
        int w = Math.max(width, Math.min(split - gap - x,
                filters.stream().mapToInt(f -> textRenderer.getWidth(caption(f))).max().orElse(0) + 24));
        int h = step * filters.size() + 2;
        fill(x + 2, y + 2, w, h, 0x77000000);
        fill(x, y, w, h, WELL);
        border(x, y, w, h, GOLD);
        for (int i = 0; i < filters.size(); i++) {
            int top = y + i * step + 1, index = i;
            var type = filters.get(i);
            boolean active = over(x, top, w, step) || choice == i;
            if (active) fill(x + 1, top, w - 2, step, ACTIVE);
            if (type == filter) diamond(x + 7, top + step/2, 2, GOLD);
            text(fit(caption(type), w - 18), x + 13, top + (step - 8)/2, active || type == filter ? GOLD : INK);
            hit(x, top, w, step, () -> selectFilter(index));
        }
    }

    private void drawMap() {
        int x = left + gap + 1, w = split - x - gap, topY = mid + gap;
        int tab = MathHelper.clamp(w / 5, 34, 56);
        int end = split - gap;
        button(label("room"), end - 2 * tab, topY, tab, 16, !plan, () -> plan = false);
        button(label("plan"), end - tab, topY, tab, 16, plan, () -> plan = true);
        var visible = lamps.stream().filter(this::inRange).filter(this::matches).toList();
        String count = label("count", visible.size(), lamps.stream().filter(this::matches).count());
        int tw = w - tab * 2 - 3, fw = Math.min(tw, 106);
        boolean hot = over(x, topY, fw, 16);
        fill(x, topY, fw, 16, filtering || hot ? ACTIVE : WELL);
        border(x, topY, fw, 16, filtering || hot || filter != Family.ALL ? GOLD : EDGE);
        text(fit(caption(filter), fw - 18), x + 5, topY + 4, filter == Family.ALL ? INK : GOLD);
        for (int i = 0; i < 3; i++)
            fill(x + fw - 10 + i, topY + (filtering ? 9 - i : 7 + i), 5 - 2*i, 1, GOLD);
        hit(x, topY, fw, 16, () -> {
            choice = filters.indexOf(filter);
            filtering = true;
        });
        if (tw >= fw + 8 + textRenderer.getWidth(count)) text(count, x + fw + 7, topY + 4, DIM);
        else if (hot) tip = count;
        int y = bar - gap - 17;
        fill(left + 1, y - 4, split - left - 1, 1, MUTED);
        int rw = w < 215 ? 0 : Math.min(54, textRenderer.getWidth(label("range")) + 9);
        if (rw > 0) text(fit(label("range"), rw - 5), x, y + 4, INK);
        String action = label(filter == Family.ALL ? "all" : "link_shown");
        int linkWidth =
                inventory
                        ? 0
                        : Math.min(w / 3, Math.max(36, textRenderer.getWidth(action) + 10));
        if (!inventory)
            button(
                    action,
                    end - linkWidth,
                    y,
                    linkWidth,
                    16,
                    false,
                    () -> {
                        for (var l : visible) if (!linked.contains(l.key)) link(l.key);
                    });
        String distance = label("blocks", radius);
        int dw = Math.min(w / 3, textRenderer.getWidth(distance) + 8);
        rightText(fit(distance, dw - 4), end - linkWidth - 4, y + 4, GOLD);
        sliderX = x + rw + 2;
        sliderWidth = w - rw - linkWidth - dw - 10;
        int handle = sliderX + Math.round(sliderWidth * (radius - 2f) / (SwitchSurvey.RADIUS - 2));
        fill(sliderX, y + 7, sliderWidth, 2, MUTED);
        fill(sliderX, y + 7, handle - sliderX, 2, GOLD);
        diamond(handle, y + 8, 4, GOLD);
        if (over(sliderX - 4, y, sliderWidth + 8, 16)) tip = label("scan");
        hit(
                sliderX - 4,
                y,
                sliderWidth + 8,
                16,
                () -> {
                    dragging = true;
                    range(mx);
                });
        y -= 18;
        drawBrightness(x, y, w);
        int sceneY = topY + (bar - mid > 210 ? 21 : 17), h = y - 5 - sceneY;
        room.draw(dc, x, sceneY, w, h, angle, plan, radius, dimming);
        var matrices = dc.getMatrices();
        matrices.push();
        matrices.translate(0, 0, 180);
        if (!plan) {
            button("‹", x, y - 22, 14, 14, false, () -> angle -= 30);
            button("›", x + 15, y - 22, 14, 14, false, () -> angle += 30);
            if (over(x, y - 22, 29, 14)) tip = label("drag");
        }
        // Submit leader lines, pins and check marks together, even with hundreds of fittings.
        dc.draw(() -> drawPins(visible, x, w, end, sceneY, sceneY + h + 5));
        if (filtering) {
            matrices.translate(0, 0, 40);
            drawFilters(x, topY + 15, fw);
        }
        matrices.pop();
    }

    private void drawPins(List<Lamp> visible, int x, int w, int end, int sceneY, int y) {
        var here = room.project(Vec3d.ofCenter(origin));
        diamond(Math.round(here.x), Math.round(here.y), 4, BASE);
        diamond(Math.round(here.x), Math.round(here.y), 3, MINT);
        if (over(Math.round(here.x) - 4, Math.round(here.y) - 4, 9, 9)) tip = label("you");
        var taken = new ArrayList<Hit>();
        int r = w < 250 ? 5 : 6;
        taken.add(
                new Hit(
                        Math.round(here.x) - r - 4,
                        Math.round(here.y) - r - 4,
                        2 * r + 9,
                        2 * r + 9,
                        null));
        if (!plan) taken.add(new Hit(x - r, y - 22 - r, 29 + 2 * r, 14 + 2 * r, null));
        for (var lamp : visible) {
            var p = room.project(SwitchRoom.centre(world, lamp.body));
            int px = Math.round(p.x), py = Math.round(p.y);
            int hx = MathHelper.clamp(px, x + r, end - r),
                    hy = MathHelper.clamp(py - (plan ? 0 : 12), sceneY + r, y - r - 6);
            // Displace overlapping pins, keeping a leader to the original fitting.
            int cx = hx, cy = hy;
            for (int j = 0; j < 80; j++) {
                boolean free = true;
                for (var other : taken)
                    if (other.contains(hx, hy)) {
                        free = false;
                        break;
                    }
                if (free) break;
                int k = j / 8 + 1;
                int dx =
                        switch (j % 8) {
                            case 0, 3, 4 -> 1;
                            case 1, 5, 6 -> -1;
                            default -> 0;
                        };
                int dy =
                        switch (j % 8) {
                            case 2, 3, 5 -> -1;
                            case 4, 6, 7 -> 1;
                            default -> 0;
                        };
                hx = MathHelper.clamp(cx + dx * k * (2 * r + 3), x + r, end - r);
                hy = MathHelper.clamp(cy + dy * k * (2 * r + 3), sceneY + r, y - r - 6);
            }
            taken.add(new Hit(hx - 2 * r - 2, hy - 2 * r - 2, 4 * r + 5, 4 * r + 5, null));
            boolean hot = over(hx - r - 1, hy - r - 1, 2 * r + 3, 2 * r + 3);
            boolean selected = linked.contains(lamp.key);
            int color = hot || lamp.key.equals(hover) ? MINT : selected ? GOLD : INK;
            var device = world.getBlockState(lamp.body);
            boolean blind = device.getBlock() instanceof BlindBlock;
            if (hot)
                tip =
                        title(lamp.body)
                                + "  ·  "
                                + label(blind ? device.get(BlindBlock.POSITION).asString() : room.lit(lamp.body) ? "on" : "off")
                                + "  ·  "
                                + lamp.body.toShortString();
            if (!plan || px != hx || py != hy) {
                int targetX = MathHelper.clamp(px, x, end);
                int targetY = MathHelper.clamp(py, sceneY, y - 6);
                if (!blind && room.lit(lamp.body)) {
                    disc(targetX, targetY, r + 1, 0x20ffbf56);
                    disc(targetX, targetY, 4, 0x30ffbf56);
                }
                line(hx, hy, targetX, targetY, color);
                diamond(targetX, targetY, 2, color);
            }
            disc(hx, hy, r + 1, WELL);
            disc(hx, hy, r, color);
            disc(hx, hy, r - 1, selected ? color : BASE);
            if (selected) {
                line(hx - 3, hy, hx - 1, hy + 2, WELL);
                line(hx - 1, hy + 2, hx + 3, hy - 2, WELL);
            } else {
                fill(hx - 2, hy, 5, 1, color);
                fill(hx, hy - 2, 1, 5, color);
            }
            if (!inventory) {
                hit(hx - r - 1, hy - r - 1, 2 * r + 3, 2 * r + 3, () -> link(lamp.key));
                hits.add(0, new Hit(px - 3, py - 3, 7, 7, () -> link(lamp.key)));
            }
        }
    }

    private void disc(int x, int y, int r, int c) {
        for (int i = -r; i <= r; i++) {
            int half = (int) Math.sqrt(r * r - i * i);
            fill(x - half, y + i, 2 * half + 1, 1, c);
        }
    }

    private void diamond(int x, int y, int r, int c) {
        for (int i = -r; i <= r; i++) {
            int n = r - Math.abs(i);
            fill(x - n, y + i, 2 * n + 1, 1, c);
        }
    }

    private void line(int x, int y, int tx, int ty, int c) {
        int n = Math.max(Math.abs(x - tx), Math.abs(y - ty));
        for (int i = 0; i < n; i++) fill(x + (tx - x) * i / n, y + (ty - y) * i / n, 1, 1, c);
    }

    private void range(double x) {
        radius =
                MathHelper.clamp(
                        2
                                + (int)
                                        Math.round(
                                                (x - sliderX)
                                                        * (SwitchSurvey.RADIUS - 2)
                                                        / sliderWidth),
                        2,
                        SwitchSurvey.RADIUS);
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        if (filtering && button != 0) {
            filtering = false;
            return true;
        }
        if (choosing && button != 0) return true;
        if (button != 0) return super.mouseClicked(x, y, button);
        if (!filtering && !choosing && !inventory && name.isMouseOver(x, y))
            return super.mouseClicked(x, y, button);
        setFocused(null);
        name.setFocused(false);
        if (waiting) return true;
        for (int i = hits.size() - 1; i >= 0; i--) {
            var h = hits.get(i);
            if (h.contains(x, y)) {
                h.action.run();
                return true;
            }
        }
        if (choosing) return true;
        if (!plan && x > left && x < split && y > mid + 20 && y < bar - 42) {
            rotating = true;
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseReleased(double x, double y, int button) {
        dimming = false;
        dragging = false;
        rotating = false;
        return super.mouseReleased(x, y, button);
    }

    @Override
    public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        if (dimming) {
            dim(x);
            return true;
        }
        if (dragging) {
            range(x);
            return true;
        }
        if (rotating) {
            angle -= dx * .75f;
            return true;
        }
        return super.mouseDragged(x, y, button, dx, dy);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double amount) {
        if (choosing || filtering) return true;
        if (x > split) {
            scroll = Math.max(0, scroll - (int) Math.signum(amount));
            return true;
        }
        radius = MathHelper.clamp(radius + (int) Math.signum(amount), 2, SwitchSurvey.RADIUS);
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (filtering) {
            switch (key) {
                case GLFW.GLFW_KEY_ESCAPE -> filtering = false;
                case GLFW.GLFW_KEY_UP -> choice = Math.floorMod(choice - 1, filters.size());
                case GLFW.GLFW_KEY_DOWN -> choice = (choice + 1) % filters.size();
                case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> selectFilter(choice);
            }
            return true;
        }
        if (choosing) {
            if (key == GLFW.GLFW_KEY_ESCAPE) cancelChoice();
            return true;
        }
        if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
            if (!inventory) submit(true);
            return true;
        }
        if (key == GLFW.GLFW_KEY_ESCAPE && name.isFocused()) {
            setFocused(null);
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }
}
