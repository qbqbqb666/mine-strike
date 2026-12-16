package dev.minestrike.skins;

public final class MusicControlsTest {
    public static void main(String[] args) {
        for (int width : new int[]{250, 410, 598, 860}) {
            for (float scale : new float[]{.5f, 1, 1.5f, 2, 3}) {
                var bar = MusicControls.layout(width * scale, 150 * scale);
                assert bar.cover() > 0 && bar.cover() + Math.min(bar.cover(),75 * scale) <= bar.button() - bar.size() / 2;
                assert bar.onButton(bar.button(),bar.y()) && !bar.onButton(bar.start(),bar.y());
                assert !bar.onRail(bar.button(),bar.y()) && bar.onRail(bar.start(),bar.y());
                assert bar.end() < width * scale && bar.end() > bar.start();
                assert bar.progress(bar.start()-30) == 0 && bar.progress(bar.end()+30) == 1;
                assert Math.abs(bar.progress((bar.start()+bar.end())/2)-.5f) < .0001f;
            }
        }
        assert MusicControls.time(0).equals("0:00");
        assert MusicControls.time(9).equals("0:09");
        assert MusicControls.time(59).equals("0:59");
        assert MusicControls.time(70).equals("1:10");
        System.out.println("PASS: MVP preview button, seek range, display scale and time");
    }
}
