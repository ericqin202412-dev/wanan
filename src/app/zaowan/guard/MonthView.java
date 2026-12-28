package app.zaowan.guard;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

/** 月历：月亮表示守住固定时段，星星表示当天的打卡。 */
public class MonthView extends View {
    private static final String[] WEEK = {"一", "二", "三", "四", "五", "六", "日"};
    private static final int GOLD = 0xFFE0A030;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float dp;
    private final int text, sub, accent;
    private int first, count, today;
    private Store store;

    public MonthView(Context c) {
        super(c);
        dp = c.getResources().getDisplayMetrics().density;
        text = c.getColor(R.color.text);
        sub = c.getColor(R.color.sub);
        accent = c.getColor(R.color.accent);
    }

    void show(Store s, int firstDay, int days, int todayDay) {
        store = s; first = firstDay; count = days; today = todayDay;
        requestLayout();
        invalidate();
    }

    static int rows(int first, int count) { return (Days.weekday(first) + count + 6) / 7; }

    @Override protected void onMeasure(int w, int h) {
        setMeasuredDimension(MeasureSpec.getSize(w), (int) (dp * (28 + 62 * rows(first, count))));
    }

    @Override protected void onDraw(Canvas c) {
        float cw = getWidth() / 7f;
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setStyle(Paint.Style.FILL);
        paint.setTextSize(13 * dp);
        paint.setColor(sub);
        for (int i = 0; i < 7; i++) c.drawText(WEEK[i], cw * (i + .5f), 16 * dp, paint);
        for (int k = 0; k < count; k++) {
            int d = first + k, pos = Days.weekday(first) + k;
            float x = cw * (pos % 7 + .5f), y = dp * (28 + 62 * (pos / 7));
            paint.setStyle(Paint.Style.FILL);
            paint.setTextSize(15 * dp);
            paint.setColor(d == today ? accent : d > today ? sub : text);
            paint.setFakeBoldText(d == today);
            c.drawText(String.valueOf(k + 1), x, y + 16 * dp, paint);
            paint.setFakeBoldText(false);
            int m = store.mark(d);
            if (m != Days.NONE) mark(c, paint, m, x, y + 31 * dp, dp, sub);
            int stars = Integer.bitCount(store.checks(d) & 7);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(GOLD);
            for (int i = 0; i < stars; i++)
                c.drawPath(star(x + (i - (stars - 1) / 2f) * 11 * dp, y + 49 * dp, 5 * dp), paint);
        }
    }

    /** 实心金月亮=守住，空心金月亮=补签，灰月亮=用过放行，短横线=没守住 */
    static void mark(Canvas c, Paint p, int m, float x, float y, float dp, int gray) {
        p.setColor(Days.counts(m) ? GOLD : gray);
        p.setStrokeWidth(1.6f * dp);
        if (m == Days.BROKEN) {
            p.setStyle(Paint.Style.STROKE);
            c.drawLine(x - 5 * dp, y, x + 5 * dp, y, p);
            return;
        }
        p.setStyle(m == Days.MADE_UP ? Paint.Style.STROKE : Paint.Style.FILL);
        Path a = new Path(), b = new Path();
        a.addCircle(x, y, 9 * dp, Path.Direction.CW);
        b.addCircle(x + 5 * dp, y - 3 * dp, 7.5f * dp, Path.Direction.CW);
        a.op(b, Path.Op.DIFFERENCE);
        c.drawPath(a, p);
    }

    static Path star(float x, float y, float r) {
        Path s = new Path();
        for (int i = 0; i < 10; i++) {
            double a = Math.PI * i / 5 - Math.PI / 2;
            float q = i % 2 == 0 ? r : r * .45f;
            float px = x + (float) Math.cos(a) * q, py = y + (float) Math.sin(a) * q;
            if (i == 0) s.moveTo(px, py); else s.lineTo(px, py);
        }
        s.close();
        return s;
    }
}
