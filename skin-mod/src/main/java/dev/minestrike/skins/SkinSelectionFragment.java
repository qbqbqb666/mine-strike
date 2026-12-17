package dev.minestrike.skins;

import icyllis.modernui.fragment.Fragment;
import icyllis.modernui.core.Context;
import icyllis.modernui.graphics.drawable.ShapeDrawable;
import icyllis.modernui.graphics.drawable.ImageDrawable;
import icyllis.modernui.graphics.Matrix;
import icyllis.modernui.mc.MinecraftSurfaceView;
import icyllis.modernui.util.DataSet;
import icyllis.modernui.view.*;
import icyllis.modernui.widget.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import com.mojang.blaze3d.systems.RenderSystem;
import com.tacz.guns.api.TimelessAPI;
import me.xjqsh.lrtactical.api.LrTacticalAPI;
import java.util.*;

public final class SkinSelectionFragment extends Fragment {
    private boolean matchPage;
    private MatchLobby.State lobby;
    private LinearLayout skinPane, matchPane, starPane, historyPane;
    private PixelTile skinTab, matchTab, starToggle, historyTab, roomInfo, teamT, teamCT, readyInfo, readyButton, endInfo, endButton, lobbyMessage, starInfo;
    private ScrollView matchViewport, historyViewport;
    private PixelTile historyBack;
    private final List<MatchHistory.Entry> history = new ArrayList<>();
    private MatchHistory.Entry selectedHistory;
    private static long historySequence;
    private long historyRequest;
    private String nextHistory = "";
    private int historyScroll;
    private final PixelTile[] seats = new PixelTile[10], remove = new PixelTile[10], add = new PixelTile[2],
            teams = new PixelTile[2], levels = new PixelTile[3];
    private final Map<String, PixelTile> starCards = new LinkedHashMap<>();
    private PixelTile dragPreview, dragSource;
    private int dragSeat = -1;
    private static final String[] LEVELS = {"easy","normal","hard"};
    private ImageView background;
    private View leftSpace;
    private LinearLayout rightSpace;
    private final SkinCatalog catalog;
    private final Map<String, String> selected;
    private boolean locked;
    private boolean saving;
    private String message;
    private SkinCatalog.Group current;
    private LinearLayout cards;
    private LinearLayout summary;
    private ScrollView cardsViewport;
    private ScrollView summaryViewport;
    private PixelTile preview;
    private PixelTile status;
    private PixelTile confirm;
    private final Map<String, PixelTile> tabs = new LinkedHashMap<>();

    public SkinSelectionFragment(SkinCatalog catalog, Map<String, String> choices, boolean locked, String message, MatchLobby.State lobby) {
        this.lobby = lobby;
        this.catalog = catalog;
        this.selected = new LinkedHashMap<>(choices);
        this.locked = locked;
        this.message = message;
        current = catalog.groups.get(0);
    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, DataSet state) {
        Context context = requireContext();
        LinearLayout panel = column(context);
        panel.setPadding(panel.dp(14), panel.dp(10), panel.dp(14), panel.dp(10));
        ShapeDrawable stone = new ShapeDrawable();
        stone.setColor(0x66D9D4C8);
        stone.setStroke(panel.dp(2), 0xA6514C42);
        panel.setBackground(stone);
        LinearLayout navigation = row(context);
        skinTab = tile(context, "皮肤选择", null, true, null);
        matchTab = tile(context, "比赛阶段", null, true, null);
        historyTab = tile(context, "历史战绩", null, true, null);
        skinTab.setOnClickListener(v -> showPage(0));
        matchTab.setOnClickListener(v -> showPage(1));
        historyTab.setOnClickListener(v -> showPage(2));
        navigation.addView(skinTab, cell(navigation, 38, 1));
        navigation.addView(matchTab, cell(navigation, 38, 1));
        navigation.addView(historyTab, cell(navigation, 38, 1));
        panel.addView(navigation, new LinearLayout.LayoutParams(-1, panel.dp(46)));
        skinPane = column(context);
        LinearLayout categories = row(context);
        for (SkinCatalog.Group group : catalog.groups) {
            PixelTile tab = tile(context, group.name, null, true, null);
            tab.setOnClickListener(v -> { current = group; cardsViewport.scrollTo(0, 0); refresh(); });
            tabs.put(group.key, tab);
            categories.addView(tab, cell(categories, 40, 1));
        }
        skinPane.addView(categories, new LinearLayout.LayoutParams(-1, panel.dp(48)));
        LinearLayout body = row(context);
        LinearLayout left = column(context);
        preview = tile(context, "", null, false, null);
        preview.framed = true;
        preview.music = new MusicControls();
        preview.setOnTouchListener(preview.music);
        preview.setOnHoverListener(preview.music::hover);
        left.addView(preview, new LinearLayout.LayoutParams(-1, left.dp(150)));
        cardsViewport = new ScrollView(context);
        cards = column(context);
        cardsViewport.addView(cards, new ViewGroup.LayoutParams(-1, -2));
        LinearLayout.LayoutParams scrollParams = new LinearLayout.LayoutParams(-1, 0, 1);
        scrollParams.setMargins(0, left.dp(8), 0, 0);
        left.addView(cardsViewport, scrollParams);
        body.addView(left, new LinearLayout.LayoutParams(0, -1, 3));
        LinearLayout right = column(context);
        right.addView(tile(context, "已选内容", null, false, null), new LinearLayout.LayoutParams(-1, right.dp(30)));
        summaryViewport = new ScrollView(context);
        summary = column(context);
        summaryViewport.addView(summary, new ViewGroup.LayoutParams(-1, -2));
        right.addView(summaryViewport, new LinearLayout.LayoutParams(-1, 0, 1));
        LinearLayout.LayoutParams sideParams = new LinearLayout.LayoutParams(0, -1, 1);
        sideParams.setMargins(body.dp(10), 0, 0, 0);
        body.addView(right, sideParams);
        skinPane.addView(body, new LinearLayout.LayoutParams(-1, 0, 1));
        status = tile(context, "", null, false, null);
        skinPane.addView(status, new LinearLayout.LayoutParams(-1, panel.dp(22)));
        LinearLayout actions = row(context);
        PixelTile close = tile(context, "返回游戏", null, true, null);
        close.setOnClickListener(v -> Minecraft.m_91087_().execute(() -> Minecraft.m_91087_().m_91152_(null)));
        confirm = tile(context, "保存选择", null, true, null);
        confirm.chosen = true;
        confirm.setOnClickListener(v -> {
            saving = true;
            message = "保存中";
            refresh();
            SkinNetwork.CHANNEL.sendToServer(new SkinNetwork.Request(true, SkinCatalog.JSON.toJson(selected)));
        });
        actions.addView(close, cell(actions, 44, 1));
        actions.addView(confirm, cell(actions, 44, 1));
        skinPane.addView(actions, new LinearLayout.LayoutParams(-1, panel.dp(48)));
        panel.addView(skinPane, new LinearLayout.LayoutParams(-1, 0, 1));
        matchViewport = new ScrollView(context);
        matchPane = column(context);
        roomInfo = tile(context, "", null, false, matchViewport);
        FrameLayout matchHeader = new FrameLayout(context);
        matchHeader.addView(roomInfo, new FrameLayout.LayoutParams(-1, -1));
        starToggle = tile(context, "★ 明星档案", null, true, matchViewport);
        starToggle.setOnClickListener(v -> showStars(!starToggle.chosen));
        starToggle.setVisibility(View.GONE);
        var small = new FrameLayout.LayoutParams(panel.dp(86), panel.dp(28), Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        small.setMargins(0, 0, panel.dp(3), 0);
        matchHeader.addView(starToggle, small);
        matchPane.addView(matchHeader, new LinearLayout.LayoutParams(-1, panel.dp(30)));
        matchPane.addView(tile(context, "选择阵营", null, false, matchViewport), new LinearLayout.LayoutParams(-1, panel.dp(26)));
        if (!ExpandedShopClient.practiceTeam.isEmpty()) {
            LinearLayout sides = row(context);
            teamT = tile(context, "T 土匪", null, true, matchViewport);
            teamCT = tile(context, "CT 反恐", null, true, matchViewport);
            teamT.setOnClickListener(v -> lobbyAction("t"));
            teamCT.setOnClickListener(v -> lobbyAction("ct"));
            sides.addView(teamT, cell(sides, 42, 1)); sides.addView(teamCT, cell(sides, 42, 1));
            matchPane.addView(sides, new LinearLayout.LayoutParams(-1, panel.dp(50)));
        } else {
            teamRow(context, 0);
            teamRow(context, 1);
            LinearLayout choices = row(context);
            choices.addView(tile(context,"人机难度",null,false,matchViewport),cell(choices,36,1));
            String[] labels = {"简单","普通","困难"};
            for (int i = 0; i < 3; i++) {
                String level = LEVELS[i];
                levels[i] = tile(context,labels[i],null,true,matchViewport);
                levels[i].setOnClickListener(v -> lobbyAction("level:" + level));
                choices.addView(levels[i],cell(choices,36,2));
            }
            matchPane.addView(choices, new LinearLayout.LayoutParams(-1, panel.dp(46)));
            matchPane.addView(tile(context, "游戏准备", null, false, matchViewport), new LinearLayout.LayoutParams(-1, panel.dp(26)));
            readyInfo = tile(context, "", null, false, matchViewport);
            matchPane.addView(readyInfo, new LinearLayout.LayoutParams(-1, panel.dp(32)));
            readyButton = tile(context, "准备游戏", null, true, matchViewport);
            readyButton.setOnClickListener(v -> lobbyAction("ready"));
            matchPane.addView(readyButton, new LinearLayout.LayoutParams(-1, panel.dp(42)));
            matchPane.addView(tile(context, "发起结束游戏", null, false, matchViewport), new LinearLayout.LayoutParams(-1, panel.dp(26)));
            endInfo = tile(context, "", null, false, matchViewport);
            matchPane.addView(endInfo, new LinearLayout.LayoutParams(-1, panel.dp(32)));
            endButton = tile(context, "发起结束游戏", null, true, matchViewport);
            endButton.setOnClickListener(v -> lobbyAction("end"));
            matchPane.addView(endButton, new LinearLayout.LayoutParams(-1, panel.dp(42)));
            lobbyMessage = tile(context, "", null, false, matchViewport);
            matchPane.addView(lobbyMessage, new LinearLayout.LayoutParams(-1, panel.dp(36)));
        }
        PixelTile back = tile(context, "返回游戏", null, true, matchViewport);
        back.setOnClickListener(v -> Minecraft.m_91087_().execute(() -> Minecraft.m_91087_().m_91152_(null)));
        matchPane.addView(back, new LinearLayout.LayoutParams(-1, panel.dp(42)));
        matchViewport.addView(matchPane, new ViewGroup.LayoutParams(-1, -2));
        matchViewport.setVisibility(View.GONE);
        panel.addView(matchViewport, new LinearLayout.LayoutParams(-1, 0, 1));
        historyViewport = new ScrollView(context);
        historyViewport.setFillViewport(true);
        historyViewport.setOnScrollChangeListener((view, x, y, oldX, oldY) -> {
            if (y > oldY) loadEarlier();
        });
        historyViewport.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            if (r-l != or-ol || b-t != ob-ot) {
                fitHistory();
                historyViewport.post(this::loadEarlier);
            }
        });
        historyPane = column(context);
        historyPane.setPadding(0, panel.dp(10), 0, 0);
        historyViewport.addView(historyPane, new ViewGroup.LayoutParams(-1, -2));
        historyViewport.setVisibility(View.GONE);
        panel.addView(historyViewport, new LinearLayout.LayoutParams(-1, 0, 1));
        historyBack = tile(context, "返回游戏", null, true, null);
        historyBack.setOnClickListener(v -> Minecraft.m_91087_().execute(() -> Minecraft.m_91087_().m_91152_(null)));
        historyBack.setVisibility(View.GONE);
        panel.addView(historyBack, new LinearLayout.LayoutParams(-1, panel.dp(42)));
        FrameLayout outer = new FrameLayout(context);
        background = new ImageView(context) {
            @Override
            protected void onSizeChanged(int width, int height, int oldWidth, int oldHeight) {
                super.onSizeChanged(width, height, oldWidth, oldHeight);
                fitBackground(width, height);
            }
        };
        ImageDrawable backdrop = new ImageDrawable("minestrike_skins", "gui/skin-background.png");
        backdrop.setFilter(false);
        background.setImageDrawable(backdrop);
        background.setScaleType(ImageView.ScaleType.MATRIX);
        outer.addView(background, new FrameLayout.LayoutParams(-1, -1));
        LinearLayout foreground = row(context);
        leftSpace = new View(context);
        rightSpace = column(context);
        rightSpace.setPadding(panel.dp(8), panel.dp(13), panel.dp(3), panel.dp(10));
        starPane = new LinearLayout(context) {
            @Override protected void onMeasure(int width, int height) {
                int h = Math.min(MeasureSpec.getSize(height), MeasureSpec.getSize(width) + dp(31));
                super.onMeasure(width, MeasureSpec.makeMeasureSpec(h, MeasureSpec.EXACTLY));
            }
        };
        starPane.setOrientation(LinearLayout.VERTICAL);
        starPane.setVisibility(View.GONE);
        starPane.setPadding(panel.dp(6), 0, panel.dp(6), panel.dp(5));
        ShapeDrawable paper = new ShapeDrawable();
        paper.setColor(0xE6D9D4C8);
        paper.setStroke(panel.dp(2), 0xA6514C42);
        starPane.setBackground(paper);
        starInfo = tile(context, "", null, false, null);
        starPane.addView(starInfo, new LinearLayout.LayoutParams(-1, panel.dp(32)));
        for (int i = 0; i < StarPlayers.ALL.size(); i += 3) {
            LinearLayout line = row(context);
            starPane.addView(line, new LinearLayout.LayoutParams(-1, 0, 1));
            for (int j = i; j < Math.min(i + 3, StarPlayers.ALL.size()); j++) {
                var star = StarPlayers.ALL.get(j);
                PixelTile card = tile(context, star.name(), null, true, null);
                card.starPhoto = StarPhoto.forPlayer(star.id());
                card.setOnTouchListener((view, event) -> dragStar(card, star.id(), event));
                starCards.put(star.id(), card);
                var params = new LinearLayout.LayoutParams(0, -1, 1);
                int gap = panel.dp(2);
                params.setMargins(gap, gap, gap, gap);
                line.addView(card, params);
            }
        }
        var drawer = new LinearLayout.LayoutParams(-1, -2);
        drawer.setMargins(0, panel.dp(44), 0, 0);
        rightSpace.addView(starPane, drawer);
        foreground.addView(leftSpace, new LinearLayout.LayoutParams(0, -1, 26));
        foreground.addView(panel, new LinearLayout.LayoutParams(0, -1, 74));
        foreground.addView(rightSpace, new LinearLayout.LayoutParams(0, -1, 0));
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(-1, -1, Gravity.CENTER);
        params.setMargins(outer.dp(12), outer.dp(12), outer.dp(12), outer.dp(12));
        outer.addView(foreground, params);
        dragPreview = tile(context, "", null, false, null);
        dragPreview.seat = 1;
        dragPreview.framed = true;
        dragPreview.setVisibility(View.INVISIBLE);
        outer.addView(dragPreview, new FrameLayout.LayoutParams(panel.dp(64), panel.dp(64), Gravity.TOP | Gravity.LEFT));
        refresh();
        refreshLobby();
        skinTab.chosen = true;
        return outer;
    }

    private void fitBackground(int width, int height) {
        var drawable = background.getDrawable();
        if (drawable == null || width <= 0 || height <= 0) return;
        float scale = Math.max((float) width / drawable.getIntrinsicWidth(), (float) height / drawable.getIntrinsicHeight());
        Matrix matrix = new Matrix();
        float offset = width - drawable.getIntrinsicWidth() * scale;
        matrix.setScaleTranslate(scale, scale, historyTab.chosen ? offset / 2 : matchPage ? offset : 0,
                (height - drawable.getIntrinsicHeight() * scale) / 2);
        background.setImageMatrix(matrix);
    }
    @Override public void onPause() {
        cancelDrag();
        preview.music.select(null);
        super.onPause();
    }
    @Override public void onResume() {
        super.onResume();
        updateMusic();
    }
    private void updateMusic() {
        String id = !matchPage && isResumed() && MusicBoxes.group(current) ? selected.get(current.key) : null;
        preview.music.select(id == null || MusicBoxes.NONE.equals(id) ? null : id);
    }
    private void showPage(int page) {
        matchPage = page != 0;
        updateMusic();
        skinPane.setVisibility(page == 0 ? View.VISIBLE : View.GONE);
        matchViewport.setVisibility(page == 1 ? View.VISIBLE : View.GONE);
        showStars(false);
        starToggle.setVisibility(page == 1 && teamT == null ? View.VISIBLE : View.GONE);
        historyViewport.setVisibility(page == 2 ? View.VISIBLE : View.GONE);
        historyBack.setVisibility(page == 2 ? View.VISIBLE : View.GONE);
        skinTab.chosen = page == 0; matchTab.chosen = page == 1; historyTab.chosen = page == 2;
        int left = page == 0 ? 26 : page == 2 ? 13 : 0;
        leftSpace.setLayoutParams(new LinearLayout.LayoutParams(0, -1, left));
        rightSpace.setLayoutParams(new LinearLayout.LayoutParams(0, -1, 26 - left));
        String image = page == 0 ? "skin" : page == 1 ? "match" : "history";
        ImageDrawable backdrop = new ImageDrawable("minestrike_skins", "gui/" + image + "-background.png");
        backdrop.setFilter(false); background.setImageDrawable(backdrop);
        fitBackground(background.getWidth(), background.getHeight());
        resetHistory();
        if (page == 1) lobbyAction("status");
    }
    private void teamRow(Context context, int side) {
        LinearLayout line = row(context);
        teams[side] = tile(context,"",null,false,matchViewport);
        teams[side].crest = side + 1;
        line.addView(teams[side],new LinearLayout.LayoutParams(0,-1,1));
        for (int i = side * 5; i < side * 5 + 5; i++) {
            int slot = i;
            FrameLayout box = new FrameLayout(context) {
                @Override protected void onMeasure(int width, int height) {
                    super.onMeasure(width, MeasureSpec.makeMeasureSpec(MeasureSpec.getSize(width),MeasureSpec.EXACTLY));
                }
            };
            seats[i] = tile(context,"",null,true,matchViewport);
            seats[i].seat = side + 1;
            seats[i].setOnClickListener(v -> lobbyAction("seat:" + slot));
            box.addView(seats[i],new FrameLayout.LayoutParams(-1,-1));
            remove[i] = tile(context,"×",null,true,matchViewport);
            remove[i].close = true;
            remove[i].setVisibility(View.GONE);
            remove[i].setOnClickListener(v -> lobbyAction("del:" + slot + ":" + remove[slot].number));
            box.addView(remove[i],new FrameLayout.LayoutParams(box.dp(19),box.dp(19),Gravity.TOP | Gravity.RIGHT));
            var params = new LinearLayout.LayoutParams(0,-2,1);
            int margin = box.dp(3);
            params.setMargins(margin,margin,margin,margin);
            line.addView(box,params);
        }
        add[side] = tile(context,"增加人机",null,true,matchViewport);
        add[side].setOnClickListener(v -> lobbyAction(side == 0 ? "add:t" : "add:ct"));
        var params = new LinearLayout.LayoutParams(0,line.dp(36),1.25f);
        params.gravity = Gravity.CENTER_VERTICAL;
        params.setMargins(line.dp(4),0,line.dp(3),0);
        line.addView(add[side],params);
        matchPane.addView(line,new LinearLayout.LayoutParams(-1,-2));
    }
    private void lobbyAction(String action) {
        Minecraft.m_91087_().execute(() -> SkinNetwork.CHANNEL.sendToServer(new SkinNetwork.LobbyAction(action)));
    }
    public void receiveLobby(MatchLobby.State state) { lobby = state; refreshLobby(); }
    private void refreshLobby() {
        if (roomInfo == null) return;
        String practiceTeam = ExpandedShopClient.practiceTeam;
        if (!practiceTeam.isEmpty()) {
            roomInfo.label = "Dust2 人机对战 · 当前阵营 " + practiceTeam.toUpperCase(Locale.ROOT);
            teamT.chosen = practiceTeam.equals("t");
            teamCT.chosen = practiceTeam.equals("ct");
            return;
        }
        if (readyInfo == null) return;
        boolean available = lobby != null && lobby.available();
        boolean started = available && lobby.started();
        String team = lobby == null ? "" : lobby.team();
        roomInfo.label = available ? "当前比赛：" + lobby.map() + (started ? "  游戏中" : "  等待准备") : "当前存档没有 CS 比赛配置";
        boolean edit = available && lobby.editable();
        var entries = new MatchSeats.Seat[10];
        if (available) for (var entry : lobby.seats()) entries[entry.index()] = entry;
        int[] counts = new int[2];
        for (int i = 0; i < seats.length; i++) {
            var entry = entries[i];
            if (entry != null) counts[i / 5]++;
            seats[i].label = entry == null ? "" : entry.name();
            seats[i].agentPortrait = entry == null ? null : AgentSkins.portrait(entry.portrait());
            seats[i].chosen = entry != null && entry.mine();
            seats[i].setEnabled(edit && entry == null);
            remove[i].number = entry == null ? 0 : entry.bot();
            remove[i].setVisibility(edit && remove[i].number > 0 ? View.VISIBLE : View.GONE);
        }
        for (int i = 0; i < 2; i++) {
            teams[i].label = (i == 0 ? "土匪 " : "反恐 ") + counts[i] + " / 5";
            add[i].setEnabled(edit && lobby.botsEnabled() && counts[i] < 5);
        }
        for (int i = 0; i < levels.length; i++) {
            levels[i].chosen = LEVELS[i].equals(available ? lobby.difficulty() : "normal");
            levels[i].setEnabled(edit && lobby.botsEnabled());
        }
        refreshStars(lobby, edit, counts);
        readyInfo.label = lobby == null ? "同步中" : "服务器人数：" + lobby.total() + (started ? "  比赛进行中" : "  已准备：" + lobby.readyCount());
        readyButton.label = started ? "比赛进行中" : lobby != null && lobby.ready() ? "取消准备" : "准备游戏";
        readyButton.chosen = lobby != null && lobby.ready();
        readyButton.setEnabled(edit && (team.equals("t") || team.equals("ct")));
        endInfo.label = !started ? "比赛开始后可发起结束" : "结束同意：" + lobby.endCount() + " / " + lobby.total();
        endButton.label = lobby != null && lobby.ending() ? "撤回结束同意" : lobby != null && lobby.endCount() > 0 ? "同意结束游戏" : "发起结束游戏";
        endButton.chosen = lobby != null && lobby.ending(); endButton.setEnabled(started);
        if (lobby != null && !lobby.message().isEmpty()) lobbyMessage.label = lobby.message();
    }

    private void resetHistory() {
        historyRequest = 0;
        history.clear();
        selectedHistory = null;
        nextHistory = "";
        historyPane.removeAllViews();
        historyViewport.scrollTo(0, 0);
        if (historyTab.chosen) requestHistory();
    }

    private void requestHistory() {
        if (historyRequest != 0 || !historyTab.chosen || selectedHistory != null) return;
        long request = historyRequest = ++historySequence;
        String before = nextHistory;
        Minecraft.m_91087_().execute(() -> SkinNetwork.CHANNEL.sendToServer(
                new SkinNetwork.HistoryRequest(request, before)));
    }

    private void loadEarlier() {
        if (!nextHistory.isEmpty() && !historyViewport.canScrollVertically(1)) requestHistory();
    }

    public void receiveHistory(long request, MatchHistory.Page page) {
        if (!historyTab.chosen || !isAdded()) return;
        if (request == 0) {
            if (selectedHistory == null) resetHistory();
            return;
        }
        if (request != historyRequest) return;
        historyRequest = 0;
        if (page == null) {
            nextHistory = "";
            if (selectedHistory == null) historyMessage("读取失败，点击历史战绩重试");
            return;
        }
        nextHistory = page.next();
        history.addAll(page.entries());
        if (selectedHistory != null) return;
        if (history.isEmpty() && nextHistory.isEmpty()) historyMessage("暂无历史战绩");
        for (var entry : page.entries()) historyHeader(entry, false);
        fitHistory();
        historyViewport.post(this::loadEarlier);
    }

    private void historyMessage(String text) {
        historyPane.addView(tile(requireContext(), text, null, false, historyViewport),
                new LinearLayout.LayoutParams(-1, historyPane.dp(42)));
    }

    private void historyHeader(MatchHistory.Entry entry, boolean detail) {
        var local = Minecraft.m_91087_().f_91074_;
        var mine = local == null ? null : HistoryPanel.viewer(entry, local.m_20148_(), local.m_36316_().getName());
        Context context = requireContext();
        PixelTile header = historyTile(context, HistoryPanel.header(entry, mine, detail));
        header.setOnClickListener(v -> {
            historyPane.removeAllViews();
            if (detail) {
                selectedHistory = null;
                for (var record : history) historyHeader(record, false);
                fitHistory();
                historyViewport.post(() -> historyViewport.scrollTo(0, historyScroll));
            } else {
                historyScroll = historyViewport.getScrollY();
                selectedHistory = entry;
                historyViewport.scrollTo(0, 0);
                historyHeader(entry, true);
                fitHistory();
            }
        });
        if (detail) {
            historyTile(context, HistoryPanel.team(entry, mine, "T"));
            historyTile(context, HistoryPanel.team(entry, mine, "CT"));
        }
    }

    private void fitHistory() {
        int width = historyViewport.getWidth(), height = historyViewport.getHeight();
        if (width <= 0 || height <= 0) return;
        int count = historyPane.getChildCount(), total = 0;
        for (int i = 0; i < count; i++) {
            PixelTile tile = (PixelTile)historyPane.getChildAt(i);
            if (tile.history == null) return;
            total += tile.history.height();
        }
        float scale = Math.min(historyPane.dp(660) / 1320f, width / 1320f);
        if (selectedHistory != null && total > 0)
            scale = Math.min(scale, (height - historyPane.dp(10) * (count + 1)) / (float)total);
        scale = Math.max(historyPane.dp(42) / 146f, scale);
        for (int i = 0; i < count; i++) {
            PixelTile tile = (PixelTile)historyPane.getChildAt(i);
            var params = tile.getLayoutParams();
            int h = (int)(tile.history.height() * scale);
            if (params.height == h) continue;
            params.height = h;
            tile.setLayoutParams(params);
        }
    }

    private PixelTile historyTile(Context context, HistoryPanel content) {
        PixelTile view = tile(context, "", null, content.header(), historyViewport);
        view.history = content;
        var params = new LinearLayout.LayoutParams(-1, view.dp(content.height() / 2));
        params.setMargins(view.dp(3), 0, view.dp(3), view.dp(10));
        historyPane.addView(view, params);
        return view;
    }

    private void showStars(boolean open) {
        cancelDrag();
        starToggle.chosen = open;
        starPane.setVisibility(open ? View.VISIBLE : View.GONE);
        if (open) matchViewport.scrollTo(0, 0);
    }

    private void refreshStars(MatchLobby.State lobby, boolean edit, int[] counts) {
        boolean supported = lobby != null && lobby.available() && lobby.botsEnabled();
        boolean full = counts[0] + counts[1] == seats.length;
        starInfo.label = lobby == null ? "同步中" : !supported ? "当前地图不支持人机"
                : !edit ? "当前无法调整阵容" : full ? "队伍已满" : "拖动选手至队伍空位";
        for (var star : StarPlayers.ALL) {
            PixelTile card = starCards.get(star.id());
            int side = 0;
            if (supported) for (var entry : lobby.seats()) {
                if (entry.bot() > 0 && star.name().equals(entry.name())) {
                    side = entry.index() / 5 + 1;
                    break;
                }
            }
            card.starSide = side;
            card.setEnabled(supported && edit && !full && side == 0);
        }
        if (dragSource != null && !dragSource.isEnabled()) cancelDrag();
        else if (dragSeat >= 0 && !seats[dragSeat].isEnabled()) highlightSeat(-1);
    }

    private boolean dragStar(PixelTile card, String id, MotionEvent event) {
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            if (!card.isEnabled() || !starToggle.chosen || event.isButtonPressed(MotionEvent.BUTTON_SECONDARY)) return false;
            dragSource = card;
            card.chosen = true;
            dragPreview.label = card.label;
            dragPreview.starPhoto = card.starPhoto;
            dragPreview.setVisibility(View.VISIBLE);
        }
        if (dragSource != card) return false;
        if (action == MotionEvent.ACTION_CANCEL) {
            cancelDrag();
            return true;
        }
        int x = Math.round(event.getRawX()), y = Math.round(event.getRawY());
        var bounds = new icyllis.modernui.graphics.Rect();
        int slot = -1;
        for (int i = 0; i < seats.length; i++) {
            PixelTile seat = seats[i];
            if (seat.isEnabled() && seat.getGlobalVisibleRect(bounds) && bounds.contains(x, y)) {
                slot = i;
                break;
            }
        }
        if (action == MotionEvent.ACTION_UP) {
            cancelDrag();
            if (slot >= 0 && card.isEnabled()) lobbyAction("hero:" + slot + ":" + id);
        } else {
            highlightSeat(slot);
            int left = x - dragPreview.getWidth() / 2;
            int top = Math.max(0, y - dragPreview.getHeight() - card.dp(6));
            dragPreview.offsetLeftAndRight(left - dragPreview.getLeft());
            dragPreview.offsetTopAndBottom(top - dragPreview.getTop());
        }
        return true;
    }

    private void highlightSeat(int slot) {
        if (dragSeat >= 0) seats[dragSeat].dropTarget = false;
        dragSeat = slot;
        if (slot >= 0) seats[slot].dropTarget = true;
    }

    private void cancelDrag() {
        if (dragSource == null) return;
        highlightSeat(-1);
        dragSource.chosen = false;
        dragSource = null;
        dragPreview.setVisibility(View.INVISIBLE);
    }

    public void receive(Map<String, String> choices, boolean locked, String message) {
        selected.clear(); selected.putAll(choices);
        this.locked = locked;
        this.message = message;
        saving = false;
        refresh();
    }

    private void refresh() {
        if (cards == null) return;
        Context context = requireContext();
        tabs.forEach((key, tile) -> tile.chosen = key.equals(current.key));
        preview.label = selectionName(current);
        preview.item = item(current, selected.get(current.key));
        preview.agentPortrait = portrait(current, selected.get(current.key));
        updateMusic();
        cards.removeAllViews();
        List<String> ids = new ArrayList<>();
        ids.add(null);
        for (SkinCatalog.Skin skin : current.skins) ids.add(skin.id);
        for (int first = 0; first < ids.size(); first += 3) {
            LinearLayout row = row(context);
            for (int i = first; i < Math.min(first + 3, ids.size()); i++) {
                String id = ids.get(i);
                String displayId = id == null ? current.baseIds.get(0) : id;
                boolean available = id == null || MineStrikeSkins.available(current, displayId);
                PixelTile card = tile(context, skinName(current, id), item(current, id), true, cardsViewport);
                card.agentPortrait = portrait(current, id);
                card.chosen = Objects.equals(selected.get(current.key), id);
                card.setEnabled(!locked && !saving && available);
                if (!available) card.label = "资源未加载";
                card.setOnClickListener(v -> {
                    if (id == null) selected.remove(current.key); else selected.put(current.key, id);
                    message = "未保存";
                    refresh();
                });
                row.addView(card, cell(row, 106, 1));
            }
            for (int i = Math.min(first + 3, ids.size()) - first; i < 3; i++) {
                row.addView(new View(context), cell(row, 106, 1));
            }
            cards.addView(row, new LinearLayout.LayoutParams(-1, cards.dp(114)));
        }
        summary.removeAllViews();
        for (SkinCatalog.Group group : catalog.groups) {
            PixelTile entry = tile(context, group.name + "\n" + selectionName(group), null, true, summaryViewport);
            entry.chosen = group == current;
            entry.setOnClickListener(v -> { current = group; cardsViewport.scrollTo(0, 0); refresh(); });
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, summary.dp(62));
            params.setMargins(0, 0, 0, summary.dp(8));
            summary.addView(entry, params);
        }
        status.label = locked ? "已锁定" : saving ? "保存中" : message != null && message.contains("已保存") ? "已保存"
                : "未保存".equals(message) ? "未保存" : message != null && message.contains("失败") ? "保存失败" : "";
        confirm.setEnabled(!locked && !saving);
        confirm.label = locked ? "已锁定" : "保存选择";
    }

    private String selectionName(SkinCatalog.Group group) { return skinName(group, selected.get(group.key)); }
    private static String skinName(SkinCatalog.Group group, String id) {
        if (MusicBoxes.group(group) && id == null) return "沿用原设置";
        return group.skins.stream().filter(s -> s.id.equals(id)).map(s -> s.name).findFirst().orElse("默认");
    }
    private static ItemStack item(SkinCatalog.Group group, String selectedId) {
        if (AgentSkins.group(group) || MusicBoxes.group(group)) return null;
        String id = selectedId == null ? group.baseIds.get(0) : selectedId;
        return MineStrikeSkins.available(group, id) ? MineStrikeSkins.preview(group, id) : ItemStack.f_41583_;
    }
    private static ResourceLocation portrait(SkinCatalog.Group group, String selectedId) {
        if (MusicBoxes.group(group)) return MusicCovers.cover(selectedId);
        return AgentSkins.group(group) ? AgentSkins.portrait(selectedId == null ? group.baseIds.get(0) : selectedId) : null;
    }
    private static LinearLayout column(Context context) {
        LinearLayout view = new LinearLayout(context); view.setOrientation(LinearLayout.VERTICAL); return view;
    }
    private static LinearLayout row(Context context) {
        LinearLayout view = new LinearLayout(context); view.setOrientation(LinearLayout.HORIZONTAL); return view;
    }
    private static LinearLayout.LayoutParams cell(View view, int height, int weight) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, view.dp(height), weight);
        params.setMargins(view.dp(3), view.dp(3), view.dp(3), view.dp(3));
        return params;
    }
    private static PixelTile tile(Context context, String label, ItemStack item, boolean button, ScrollView clip) {
        return new PixelTile(context, label, item, button, clip);
    }

    private record StarPhoto(ResourceLocation texture, int width, int height, int top) {
        static StarPhoto forPlayer(String id) {
            var texture = new ResourceLocation(MineStrikeSkins.ID, "textures/gui/stars/" + id + ".png");
            return switch (id) {
                case "donk" -> new StarPhoto(texture, 404, 559, 60);
                case "monesy" -> new StarPhoto(texture, 402, 561, 60);
                case "zywoo" -> new StarPhoto(texture, 406, 561, 60);
                case "apex" -> new StarPhoto(texture, 406, 567, 60);
                case "karrigan" -> new StarPhoto(texture, 406, 506, 6);
                case "im" -> new StarPhoto(texture, 403, 561, 60);
                case "bit" -> new StarPhoto(texture, 403, 561, 60);
                case "niko" -> new StarPhoto(texture, 402, 559, 60);
                case "heavygod" -> new StarPhoto(texture, 405, 506, 6);
                default -> throw new IllegalArgumentException(id);
            };
        }

        void draw(GuiGraphics g, int inset, int w, int h) {
            int sourceWidth = width - 8;
            int sourceHeight = Math.min(height - top - 60, Math.round((float) sourceWidth * h / w));
            int imageWidth = Math.min(w, Math.round((float) sourceWidth * h / sourceHeight));
            int x = (w-imageWidth)/2 + inset;
            g.m_280411_(texture, x, inset, imageWidth, h, 4, top, sourceWidth, sourceHeight, width, height);
            if (top < 55) {
                int tagWidth = (imageWidth * 103 + sourceWidth - 1) / sourceWidth;
                int tagHeight = (h * (56-top) + sourceHeight - 1) / sourceHeight;
                g.m_280411_(texture, x, inset, tagWidth, tagHeight, 4, 57, 103, 28, width, height);
            }
        }
    }

    private static final class PixelTile extends MinecraftSurfaceView implements MinecraftSurfaceView.Renderer {
        private static final ResourceLocation PIXEL_FONT = new ResourceLocation("minestrike_skins", "pixel");
        private volatile String label;
        private volatile ItemStack item;
        private volatile ResourceLocation agentPortrait;
        private volatile boolean chosen;
        private boolean largeText;
        private boolean framed, close;
        private volatile StarPhoto starPhoto;
        private volatile boolean dropTarget;
        private volatile int starSide;
        private HistoryPanel history;
        private MusicControls music;
        private int seat, crest, number;
        private final boolean button;
        private final ScrollView clip;
        private int width;
        private int height;

        PixelTile(Context context, String label, ItemStack item, boolean button, ScrollView clip) {
            super(context);
            this.label = label;
            this.item = item;
            this.button = button;
            this.clip = clip;
            setSoundEffectsEnabled(button);
            setRenderer(this);
        }
        @Override
        public void playSoundEffect(int effect) {
            if (!button || !isEnabled() || !isSoundEffectsEnabled()) return;
            Minecraft minecraft = Minecraft.m_91087_();
            minecraft.execute(() -> minecraft.m_91106_().m_120367_(
                    SimpleSoundInstance.m_263171_(SoundEvents.f_12490_, 1.0F)));
        }
        public void onSurfaceChanged(int width, int height) { this.width = width; this.height = height; }
        public void onDraw(GuiGraphics graphics, int mouseX, int mouseY, float tick, double guiScale, float alpha) {
            if (!isShown() || width <= 0 || height <= 0) return;
            if (clip != null) {
                int[] own = new int[2], viewport = new int[2];
                getLocationInWindow(own);
                clip.getLocationInWindow(viewport);
                int[] bounds = PreviewGeometry.intersection(own[0], own[1], width, height,
                        viewport[0], viewport[1], clip.getWidth(), clip.getHeight());
                if (bounds == null) return;
                RenderSystem.enableScissor(bounds[0], Minecraft.m_91087_().m_91268_().m_85442_() - bounds[3],
                        bounds[2] - bounds[0], bounds[3] - bounds[1]);
            }
            float w = (float) (width / guiScale), h = (float) (height / guiScale);
            var pose = graphics.m_280168_();
            pose.m_85836_();
            try {
                graphics.m_280246_(1, 1, 1, alpha);
                boolean pressed = button && isPressed() && isEnabled();
                int edge = Math.max(1, Math.round(dp(2) / (float) guiScale));
                if (history != null) {
                    history.draw(graphics, w, h, isHovered() || pressed);
                    return;
                }
                if (framed && seat != 0) pose.m_252880_(0, 0, 160);
                if (button || framed) drawBlock(graphics, Math.round(w), Math.round(h), edge, pressed);
                if (music != null) w = music.draw(graphics, w, h, edge);
                if (pressed) pose.m_252880_(0, edge, 0);
                StarPhoto photo = starPhoto;
                if (photo != null) {
                    drawStar(graphics, photo, Math.round(w), Math.round(h), edge);
                    return;
                }
                if (seat != 0 || crest != 0 || close) {
                    drawSeat(graphics, Math.round(w), Math.round(h), edge);
                    return;
                }
                ItemStack stack = item;
                ResourceLocation portrait = agentPortrait;
                if (portrait != null) {
                    int imageH = Math.max(1, Math.round(h - dp(26) / (float)guiScale - edge * 4));
                    boolean music = MusicCovers.isMusicCover(portrait);
                    if (music) imageH = Math.min(imageH, Math.max(1,Math.round(w - edge * 6)));
                    int imageW = Math.max(1, Math.round(Math.min(w - edge * 6, imageH * (music ? 1 : 260f / 540))));
                    graphics.m_280163_(portrait, Math.round((w - imageW) / 2), edge * 2, 0, 0, imageW, imageH, imageW, imageH);
                    graphics.m_280262_();
                }
                if (stack != null && !stack.m_41619_()) {
                    float textSpace = dp(26) / (float) guiScale;
                    float size = Math.max(1, Math.min(w * 0.82f, h - textSpace - edge * 4));
                    pose.m_85836_();
                    pose.m_252880_((w - size) / 2, edge * 3, 0);
                    ResourceLocation texture = TimelessAPI.getGunDisplay(stack).map(display -> display.getSlotTexture())
                            .orElseGet(() -> LrTacticalAPI.getMeleeDisplay(stack).map(display -> display.getSlotTexture()).orElse(null));
                    if (texture != null) {
                        int pixels = Math.max(1, Math.round(size));
                        graphics.m_280163_(texture, 0, 0, 0, 0, pixels, pixels, pixels, pixels);
                    } else {
                        pose.m_85841_(size / 16, size / 16, 1);
                        graphics.m_280480_(stack, 0, 0);
                    }
                    graphics.m_280262_();
                    pose.m_85849_();
                }
                float textScale = dp(largeText ? 18 : 12) / (float) guiScale / 9;
                pose.m_85836_();
                pose.m_85841_(textScale, textScale, 1);
                var font = Minecraft.m_91087_().f_91062_;
                var text = Component.m_237113_(label).m_6270_(Style.f_131099_.m_131150_(PIXEL_FONT));
                var lines = font.m_92923_(text, Math.max(16, (int) ((w - edge * 6) / textScale)));
                int count = Math.min(2, lines.size());
                float y = stack != null || portrait != null ? (h - dp(22) / (float) guiScale) / textScale : h / textScale / 2 - count * 5;
                int color = !button && !framed ? 0xFF38352F : !isEnabled() && button ? 0xFFCCCCCC
                        : chosen || button && isHovered() ? 0xFFFFFFA0 : 0xFFF0F0F0;
                for (int i = 0; i < count; i++) {
                    var line = lines.get(i);
                    graphics.m_280649_(font, line, Math.round((w / textScale - font.m_92724_(line)) / 2), Math.round(y + i * 10), color, true);
                }
                graphics.m_280262_();
                pose.m_85849_();
                if (chosen && button && (stack != null || portrait != null)) {
                    float badgeScale = dp(10) / (float) guiScale / 9;
                    pose.m_85836_();
                    pose.m_85841_(badgeScale, badgeScale, 1);
                    var badge = Component.m_237113_("已选").m_6270_(Style.f_131099_.m_131150_(PIXEL_FONT));
                    int badgeX = Math.round(edge * 4 / badgeScale);
                    int badgeY = Math.round(edge * 4 / badgeScale);
                    graphics.m_280509_(badgeX - 2, badgeY - 2, badgeX + font.m_92852_(badge) + 2, badgeY + 11, 0xFF353D2B);
                    graphics.m_280614_(font, badge, badgeX, badgeY, 0xFFFFFFA0, true);
                    graphics.m_280262_();
                    pose.m_85849_();
                }
            } finally {
                graphics.m_280246_(1, 1, 1, 1);
                pose.m_85849_();
            }
        }

        private void caption(GuiGraphics g, String value, int w, int cy, float size, int color) {
            var font = Minecraft.m_91087_().f_91062_;
            var text = Component.m_237113_(value).m_6270_(Style.f_131099_.m_131150_(PIXEL_FONT));
            int pixels = Math.max(1,font.m_92852_(text));
            float scale = Math.min(size / 9, w * .91f / pixels);
            var pose = g.m_280168_();
            pose.m_85836_();
            pose.m_85841_(scale,scale,1);
            g.m_280614_(font,text,Math.round((w / scale - pixels) / 2),Math.round(cy / scale - 4),color,true);
            g.m_280262_();
            pose.m_85849_();
        }
        private void drawStar(GuiGraphics g, StarPhoto photo, int w, int h, int e) {
            int b = e * 2, iw = w - b * 2, ih = h * 3 / 4 - b;
            if (iw <= 0 || ih <= 0) return;
            int side = starSide;
            int tint = side == 1 ? 0xFF905225 : side == 2 ? 0xFF345F7B
                    : chosen || isHovered() && isEnabled() ? 0xFF637942 : 0xFF303337;
            g.m_280509_(b, b, w-b, h-b, 0xFF1C2129);
            photo.draw(g, b, iw, ih);
            g.m_280262_();
            g.m_280509_(b, b+ih, w-b, h-b, tint);
            g.m_280509_(b, b+ih, w-b, b+ih+e, side == 1 ? 0xFFFFB55D : side == 2 ? 0xFF94D6FF : 0xFF777777);
            caption(g, label, w, (h+ih)/2, h*.16f, chosen ? 0xFFFFFF96 : 0xFFFFFFFF);
            if (side != 0) {
                int size = Math.min(w, h) / 4;
                var pose = g.m_280168_();
                pose.m_85836_();
                pose.m_252880_(w-b-size, b, 0);
                g.m_280509_(0, 0, size, size, tint);
                caption(g, side == 1 ? "T" : "CT", size, size/2, size*.64f, 0xFFFFFFFF);
                pose.m_85849_();
            }
            g.m_280262_();
        }

        private void drawSeat(GuiGraphics g,int w,int h,int e) {
            int x = w / 2, y = h / 2;
            if (close) {
                g.m_280509_(e,e,w-e,h-e,isHovered() ? 0xFFE34936 : 0xFF95382E);
                caption(g,"×",w,y,h*.67f,0xFFFFFFFF);
            } else if (crest != 0) {
                int r = Math.min(w,h) / 4, c = crest == 1 ? 0xFF9C5926 : 0xFF345B7B;
                g.m_280509_(x-r,y-r-e*3,x+r,y+r-e*3,c);
                for (int i=1; i<=3; i++) g.m_280509_(x-r+i*r/4,y+r-e*3+(i-1)*e,x+r-i*r/4,y+r-e*3+i*e,c);
                caption(g,crest == 1 ? "T" : "CT",w,y-e*3,r*1.1f,0xFFFFEDC2);
                caption(g,label,w,h*5/6,h*.16f,0xFFFFFFFF);
            } else {
                int b = e*2;
                g.m_280509_(b,b,w-b,h-b,dropTarget ? 0xFF708837 : chosen ? 0xCC758348 : seat == 1 ? 0x55754727 : 0x55294561);
                ResourceLocation portrait = agentPortrait;
                if (portrait == null) {
                    int r = Math.max(2,w/7), c = dropTarget || isEnabled() && isHovered() ? 0xFFFFFF90 : 0xFFECE9DB;
                    g.m_280509_(x-e,y-r,x+e,y+r,c);
                    g.m_280509_(x-r,y-e,x+r,y+e,c);
                } else {
                    int iw = Math.max(1,w-b*2), ih = Math.max(1,h*3/4-b);
                    g.m_280163_(portrait,b,b,iw*40/180,ih*35/127,iw,ih,iw*260/180,ih*540/127);
                    g.m_280262_();
                    g.m_280509_(b,b+ih,w-b,h-b,chosen ? 0xFF46522A : 0xDF25272A);
                    caption(g,label,w,(h+ih)/2,h*.15f,chosen ? 0xFFFFFF96 : 0xFFFFFFFF);
                }
            }
            g.m_280262_();
        }

        private void drawBlock(GuiGraphics g, int w, int h, int edge, boolean pressed) {
            int fill = chosen ? 0xCC829363 : framed ? 0x99B6B1A6 : isHovered() && isEnabled() ? 0xCCAAA79D : 0xB0969389;
            int light = pressed ? 0xFF57534B : chosen ? 0xFFC0CF9B : 0xFFD9D5CA;
            int shadow = pressed ? 0xFFAAAAAA : 0xFF303030;
            g.m_280509_(0, 0, w, edge, 0xCC111111);
            g.m_280509_(0, h - edge, w, h, 0xCC111111);
            g.m_280509_(0, edge, edge, h - edge, 0xCC111111);
            g.m_280509_(w - edge, edge, w, h - edge, 0xCC111111);
            g.m_280509_(edge, edge, w - edge, h - edge, fill);
            g.m_280509_(edge, edge, w - edge, edge * 2, light);
            g.m_280509_(edge, edge, edge * 2, h - edge, light);
            g.m_280509_(edge, h - edge * 2, w - edge, h - edge, shadow);
            g.m_280509_(w - edge * 2, edge, w - edge, h - edge, shadow);
            for (int y = edge * 3; y < h - edge * 3; y += edge * 5) {
                for (int x = edge * 3; x < w - edge * 3; x += edge * 7) {
                    int tint = ((x / edge + y / edge) % 3 == 0) ? 0x0DFFFFFF : 0x0C000000;
                    g.m_280509_(x, y, x + edge, y + edge, tint);
                }
            }
            if (chosen) {
                g.m_280509_(edge * 2, edge * 2, w - edge * 2, edge * 3, 0xFFD4C46E);
                g.m_280509_(edge * 2, h - edge * 3, w - edge * 2, h - edge * 2, 0xFFD4C46E);
                g.m_280509_(edge * 2, edge * 2, edge * 3, h - edge * 2, 0xFFD4C46E);
                g.m_280509_(w - edge * 3, edge * 2, w - edge * 2, h - edge * 2, 0xFFD4C46E);
            }
        }
    }
}
