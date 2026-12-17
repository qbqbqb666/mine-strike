package dev.minestrike.skins;

import dev.minestrike.skins.MatchHistory.Entry;
import dev.minestrike.skins.MatchHistory.Player;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import java.util.*;

record HistoryPanel(Entry entry, Player mine, boolean detail, String side, List<Player> players) {
    private static final Style FONT = Style.f_131099_.m_131150_(new ResourceLocation(MineStrikeSkins.ID, "pixel"));
    private static final ResourceLocation DUEL = texture("duel");
    private static final Map<String,ResourceLocation> MAPS = Map.of(
            "dust2", texture("dust2"), "mirage", texture("mirage"), "nuke", texture("nuke"));
    private static final int WHITE = 0xFFFFF5E5, GOLD = 0xFFFFE184, ORANGE = 0xFFFFBE65, BLUE = 0xFF91D9FF;
    private static final int[] COLUMNS = {490, 622, 754, 975, 1200};
    private static final String[] LABELS = {"击杀", "死亡", "助攻", "伤害", "Rating"};

    private static ResourceLocation texture(String file) {
        return new ResourceLocation(MineStrikeSkins.ID, "textures/gui/history/" + file + ".png");
    }

    static Player viewer(Entry entry, UUID id, String name) {
        Player legacy = null;
        for (Player p : entry.players()) {
            if (id.equals(p.id())) return p;
            if (p.id() == null && name.equalsIgnoreCase(p.name())) {
                if (legacy != null) return null;
                legacy = p;
            }
        }
        return legacy;
    }

    static HistoryPanel header(Entry entry, Player mine, boolean detail) {
        return new HistoryPanel(entry, mine, detail, null, List.of());
    }

    static HistoryPanel team(Entry entry, Player mine, String side) {
        return new HistoryPanel(entry, mine, true, side,
                entry.players().stream().filter(p -> side.equals(p.team())).toList());
    }

    boolean header() { return side == null; }
    int height() { return header() ? 146 : 82 + players.size() * 54; }

    void draw(GuiGraphics g, float width, float height, boolean hover) {
        var pose = g.m_280168_();
        pose.m_85836_();
        pose.m_85841_(width / 1320, height / height(), 1);
        if (header()) drawHeader(g, hover);
        else drawTeam(g);
        g.m_280262_();
        pose.m_85849_();
    }

    private String winner() {
        return entry.tScore() == entry.ctScore() ? "" : entry.tScore() > entry.ctScore() ? "T" : "CT";
    }

    private void drawHeader(GuiGraphics g, boolean hover) {
        box(g, 0, 0, 1320, 146, 0xFF241F1A);
        box(g, 5, 5, 1310, 136, hover ? GOLD : 0xFFBE995E);
        box(g, 8, 8, 1304, 130, 0xFF24272C);
        box(g, 10, 10, 465, 126, 0xFF372C24);
        box(g, 845, 10, 465, 126, 0xFF222F3A);
        g.m_280163_(DUEL, 10, 10, 0, 98, 216, 126, 565, 353);
        g.m_280163_(DUEL, 1094, 10, 464, 126, 216, 126, 680, 425);
        g.m_280262_();
        for (int i = 0; i < 12; i++) {
            int fade = (i * 22) << 24;
            box(g, 178 + i*4, 10, 4, 126, fade | 0x372C24);
            box(g, 1138 - i*4, 10, 4, 126, fade | 0x222F3A);
            box(g, 415 + i*5, 10, 5, 126, fade | 0x24272C);
            box(g, 900 - i*5, 10, 5, 126, fade | 0x24272C);
        }
        for (int x : new int[]{4, 1284}) {
            box(g, x, 4, 32, 5, 0xFFFFDC98);
            box(g, x, 137, 32, 5, 0xFFFFDC98);
            int edge = x == 4 ? 4 : 1311;
            box(g, edge, 4, 5, 16, 0xFFFFDC98);
            box(g, edge, 126, 5, 16, 0xFFFFDC98);
        }
        String map = entry.map().toLowerCase(Locale.ROOT);
        ResourceLocation photo = MAPS.get(map);
        if (photo != null) {
            box(g, 225, 34, 120, 78, 0xFFBB9663);
            box(g, 227, 36, 116, 74, 0xFF161515);
            g.m_280163_(photo, 230, 39, 0, 0, 110, 68, 110, 68);
            g.m_280262_();
        }
        int left = photo == null ? 225 : 361;
        text(g, map.toUpperCase(Locale.ROOT), left, detail ? 56 : 73, (detail ? 551 : 465)-left, 33, WHITE, false);
        text(g, entry.time(), detail ? left : 773, detail ? 96 : 73, detail ? 553-left : 194, detail ? 19 : 21, 0xFFE4DDCD, false);
        int gap = detail ? 55 : 48;
        if (detail) {
            label(g, "T", 547, 73, 36, 29, ORANGE);
            label(g, "CT", 774, 73, 46, 29, BLUE);
        }
        label(g, String.valueOf(entry.tScore()), 660-gap, 73, 78, detail ? 61 : 52, ORANGE);
        label(g, ":", 660, 72, 22, 42, WHITE);
        label(g, String.valueOf(entry.ctScore()), 660+gap, 73, 78, detail ? 61 : 52, BLUE);
        String winner = winner();
        boolean personal = mine != null && !winner.isEmpty(), win = personal && winner.equals(mine.team());
        String result = winner.isEmpty() ? "平局" : mine == null ? winner + " 胜" : win ? "胜利" : "失败";
        int x = detail ? 844 : 476, w = detail ? 87 : 78;
        box(g, x, 50, w, 46, !personal ? 0xFFA3997E : win ? 0xFF7FBA82 : 0xFFD1745E);
        box(g, x+2, 52, w-4, 42, !personal ? 0xFF454342 : win ? 0xFF284E38 : 0xFF692F2A);
        label(g, result, x+w/2, 73, w-6, 24, !personal ? WHITE : win ? 0xFFB5F8B7 : 0xFFFFB5A6);
        int button = detail ? 950 : 978;
        box(g, button, 45, 1087-button, 56, 0xFF161716);
        box(g, button+3, 48, 1081-button, 50, 0xFFA49D83);
        box(g, button+6, 51, 1078-button, 47, 0xFF36332C);
        box(g, button+6, 51, 1075-button, 44, hover ? 0xFF76894D : 0xFF666351);
        label(g, detail ? "‹ 返回列表" : "详情 ›", (button+1087)/2, 73, 1070-button, 22, hover ? GOLD : WHITE);
    }

    private void drawTeam(GuiGraphics g) {
        boolean t = side.equals("T");
        int accent = t ? ORANGE : BLUE;
        box(g, 0, 0, 1320, height(), 0xFF1C1919);
        box(g, 5, 5, 1310, height()-10, t ? 0xFFC79250 : 0xFF6097BD);
        box(g, 7, 7, 1306, height()-14, 0xFF121417);
        box(g, 10, 10, 1300, 61, t ? 0xFF42372D : 0xFF2C3D4F);
        for (int i = 0; i < 20; i++)
            box(g, 10+20*i, 10, 20, 61, (210-10*i) << 24 | (t ? 0x96481A : 0x18669F));
        box(g, 10, 10, 1300, 3, 0x22FFFFFF);
        shield(g, t, accent);
        text(g, t ? "T 土匪" : "CT 反恐", 86, 41, 125, 28, WHITE, false);
        if (side.equals(winner())) {
            cup(g);
            text(g, "胜方", 253, 41, 90, 22, GOLD, false);
        }
        for (int i = 0; i < LABELS.length; i++) label(g, LABELS[i], COLUMNS[i], 41, 115, 23, WHITE);
        double best = entry.players().stream().mapToDouble(Player::rating).max().orElse(0);
        for (int i = 0; i < players.size(); i++) {
            Player p = players.get(i);
            int top = 74 + i*54, cy = top + 26;
            boolean local = p == mine;
            box(g, 10, top, 1300, 53, t ? 0xFF2E2926 : 0xFF1F2A35);
            if (i % 2 == 1) box(g, 10, top, 1300, 53, 0x0BFFFFFF);
            if (local) {
                box(g, 10, top, 1300, 53, 0x2AEAC262);
                box(g, 10, top, 6, 53, GOLD);
                box(g, 10, top+51, 1300, 2, 0x55EFC563);
            }
            box(g, 10, top, 1300, 1, local ? 0x66EFC563 : 0x1BFFFFFF);
            ResourceLocation face = AgentSkins.portrait(p.portrait());
            if (face == null) face = AgentSkins.portrait(t ? "minestrike_skins:t1_phoenix" : "minestrike_skins:ct1_sas");
            box(g, 32, cy-21, 42, 42, local ? GOLD : 0xFF6A6C6C);
            box(g, 34, cy-19, 38, 38, 0xFF171A20);
            g.m_280163_(face, 34, cy-19, 22, 11, 38, 38, 82, 171);
            g.m_280262_();
            int nameWidth = text(g, p.name(), 93, cy, local ? 261 : 310, 23, local ? GOLD : WHITE, false);
            if (local) {
                box(g, 110+nameWidth, cy-13, 32, 26, GOLD);
                label(g, "我", 126+nameWidth, cy, 27, 18, 0xFF3C2B17);
            }
            label(g, String.valueOf(p.kills()), COLUMNS[0], cy, 112, 24, p.kills() > 0 ? accent : WHITE);
            label(g, String.valueOf(p.deaths()), COLUMNS[1], cy, 112, 24, WHITE);
            label(g, String.valueOf(p.assists()), COLUMNS[2], cy, 112, 24, WHITE);
            label(g, String.valueOf(Math.round(p.damage())), COLUMNS[3], cy, 160, 24, WHITE);
            boolean topRated = p.rating() == best;
            if (topRated) label(g, "★", COLUMNS[4]-48, cy, 29, 24, GOLD);
            label(g, String.format(Locale.ROOT, "%.2f", p.rating()), COLUMNS[4], cy, 84, 24, topRated ? GOLD : WHITE);
        }
    }

    private static void shield(GuiGraphics g, boolean t, int accent) {
        box(g, 34, 25, 36, 23, accent);
        box(g, 40, 21, 24, 4, accent);
        for (int i=0; i<3; i++) box(g, 38+4*i, 48+4*i, 28-8*i, 4, accent);
        box(g, 38, 29, 28, 16, t ? 0xFF583319 : 0xFF23496F);
        if (t) label(g, "★", 52, 37, 26, 19, accent);
        else box(g, 50, 27, 4, 21, accent);
    }

    private static void cup(GuiGraphics g) {
        box(g, 212, 29, 30, 11, GOLD);
        box(g, 215, 32, 24, 5, 0xFF534A34);
        box(g, 218, 27, 18, 16, GOLD);
        box(g, 222, 43, 10, 3, GOLD);
        box(g, 225, 46, 4, 6, GOLD);
        box(g, 219, 52, 16, 3, GOLD);
        box(g, 220, 29, 3, 9, 0xFFFFF3CE);
    }

    private static void box(GuiGraphics g, int x, int y, int w, int h, int color) {
        g.m_280509_(x, y, x+w, y+h, color);
    }

    private static void label(GuiGraphics g, String value, int cx, int cy, int width, int size, int color) {
        text(g, value, cx, cy, width, size, color, true);
    }

    private static int text(GuiGraphics g, String value, int x, int cy, int width, int size, int color, boolean center) {
        var font = Minecraft.m_91087_().f_91062_;
        var line = Component.m_237113_(value).m_6270_(FONT);
        int length = Math.max(1, font.m_92852_(line));
        float scale = Math.min(size / 9f, width / (float) length);
        var pose = g.m_280168_();
        pose.m_85836_();
        pose.m_252880_(center ? x - length*scale/2 : x, cy-4*scale, 0);
        pose.m_85841_(scale, scale, 1);
        g.m_280614_(font, line, 0, 0, color, color != 0xFF3C2B17);
        pose.m_85849_();
        return Math.round(length * scale);
    }
}

