package dev.minestrike.skins;

import icyllis.modernui.view.MotionEvent;
import icyllis.modernui.view.View;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

final class MusicControls implements View.OnTouchListener {
    record Layout(float cover, float button, float y, float size, float start, float end) {
        boolean onButton(float x, float py) {
            return Math.abs(x - button) <= size / 2 && Math.abs(py - y) <= size / 2;
        }
        boolean onRail(float x, float py) {
            return x >= start - size * .2f && x <= end + size * .2f && Math.abs(py - y) <= size * .4f;
        }
        float progress(float x) { return Math.max(0, Math.min(1, (x - start) / (end - start))); }
    }

    static Layout layout(float width, float height) {
        float size = Math.min(height * .30f, width * .15f);
        float cover = Math.min(width * .28f, width * .5f - size * 2);
        float button = cover + Math.min(height * .78f, width * .32f);
        return new Layout(cover, button, height * .46f, size, button + size * .89f, width - cover * .48f);
    }

    private volatile MusicPreview track;
    private volatile boolean pressed, hovering, seeking;
    private float lastFraction;

    void select(String id) {
        if (track != null && track.id.equals(id)) return;
        if (track != null) track.close();
        pressed = hovering = seeking = false;
        track = id == null ? null : new MusicPreview(id);
    }

    boolean hover(View view, MotionEvent e) {
        hovering = e.getActionMasked() != MotionEvent.ACTION_HOVER_EXIT &&
                layout(view.getWidth(),view.getHeight()).onButton(e.getX(),e.getY());
        return false;
    }

    @Override public boolean onTouch(View view, MotionEvent e) {
        MusicPreview music = track;
        if (music == null) return false;
        Layout l = layout(view.getWidth(), view.getHeight());
        float x = e.getX(), y = e.getY();
        int action = e.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            if ((e.getButtonState() & MotionEvent.BUTTON_SECONDARY) != 0) return false;
            pressed = l.onButton(x, y);
            seeking = !pressed && l.onRail(x, y);
        }
        if (!pressed && !seeking) return false;
        boolean release = action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL;
        if (seeking) {
            if (action != MotionEvent.ACTION_CANCEL) lastFraction = l.progress(x);
            float fraction = lastFraction;
            Minecraft.m_91087_().execute(() -> music.seek(fraction, release));
        } else if (action == MotionEvent.ACTION_UP && l.onButton(x, y)) {
            Minecraft.m_91087_().execute(music::toggle);
        }
        if (release) pressed = seeking = false;
        return true;
    }

    static String time(int seconds) {
        return seconds / 60 + ":" + (seconds % 60 < 10 ? "0" : "") + seconds % 60;
    }

    float draw(GuiGraphics g, float w, float h, int edge) {
        MusicPreview music = track;
        if (music == null) return w;
        music.tick();
        var l = layout(w,h);
        int y = Math.round(l.y);
        int r = Math.round(l.size / 2), e = Math.max(1, Math.min(edge, r / 8));
        drawButton(g, music, Math.round(l.button), y, r, e);
        drawRail(g, music, Math.round(l.start), Math.round(l.end), y, r, e);
        return l.cover * 2;
    }

    private void drawButton(GuiGraphics g, MusicPreview music, int x, int y, int r, int e) {
        int face = music.failed() ? 0xFF75716A : pressed ? 0xFF596640 : hovering ? 0xFF9CAA67 : 0xFF788A50;
        g.m_280509_(x-r, y-r, x+r, y+r, 0xFF2D2B24);
        g.m_280509_(x-r+e, y-r+e, x+r-e, y+r-e, pressed ? 0xFF454A32 : 0xFFCED397);
        g.m_280509_(x-r+2*e, y-r+2*e, x+r-e, y+r-e, 0xFF444830);
        g.m_280509_(x-r+2*e, y-r+2*e, x+r-2*e, y+r-2*e, face);
        int cy = y + (pressed ? e : 0), ink = 0xFFFFF7CF;
        int a = Math.max(2, Math.round(r * .45f));
        if (music.playing()) {
            g.m_280509_(x-a,cy-a,x-a/4,cy+a,ink);
            g.m_280509_(x+a/4,cy-a,x+a,cy+a,ink);
        } else {
            int width = Math.round(a * 1.7f), left = x - width / 3;
            for (int i = 0; i < width; i++) {
                int half = Math.max(1, Math.round(a * (width-i) / (float)width));
                g.m_280509_(left+i, cy-half, left+i+1, cy+half, ink);
            }
        }
    }

    private void drawRail(GuiGraphics g, MusicPreview music, int start, int end, int y, int r, int e) {
        float ratio = music.duration() > 0 ? music.position() / music.duration() : 0;
        int thumb = Math.round(start + (end-start)*ratio);
        int t = Math.max(1, r/9), knob = Math.max(2,t*2);
        g.m_280509_(start-t,y-t-e,end+t,y+t+e,0xFF332F27);
        g.m_280509_(start,y-t,end,y+t,0xFF736B5D);
        g.m_280509_(start,y-t,thumb,y+t,0xFFECD272);
        g.m_280509_(thumb-knob,y-3*t,thumb+knob,y+3*t,0xFF38342C);
        g.m_280509_(thumb-knob+e,y-3*t+e,thumb+knob-e,y+3*t-e,seeking ? 0xFFFFE47D : 0xFFFFF3CB);
        var font = Minecraft.m_91087_().f_91062_;
        String elapsed = time(ratio >= 1 ? (int)Math.ceil(music.duration()) : (int)music.position());
        String total = music.failed() ? "无法试听" : music.duration() > 0 ? time((int)Math.ceil(music.duration())) : "--:--";
        float scale = Math.min(r * .058f,(end-start)/(float)(font.m_92895_(elapsed)+font.m_92895_(total)+8));
        var pose = g.m_280168_();
        pose.m_85836_();
        pose.m_85841_(scale,scale,1);
        int line = Math.round((y + r*.55f)/scale);
        g.m_280056_(font,elapsed,Math.round(start/scale),line,0xFFFFFFFF,true);
        g.m_280056_(font,total,Math.round(end/scale)-font.m_92895_(total),line,0xFFFFFFFF,true);
        g.m_280262_();
        pose.m_85849_();
    }
}
