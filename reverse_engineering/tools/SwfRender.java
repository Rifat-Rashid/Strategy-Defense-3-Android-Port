import com.jpexs.decompiler.flash.SWF;
import com.jpexs.decompiler.flash.exporters.commonshape.Matrix;
import com.jpexs.decompiler.flash.tags.DefineSpriteTag;
import com.jpexs.decompiler.flash.tags.base.*;
import com.jpexs.decompiler.flash.timeline.*;
import com.jpexs.decompiler.flash.types.*;
import com.jpexs.helpers.SerializableImage;
import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.*;
import java.util.*;

/**
 * Renders SWF symbols to trimmed PNG frames and records the registration point
 * (Flash symbol origin) of each frame inside the trimmed image.
 *
 * Job file, one job per line ("#" comments):
 *   name ; target ; zoom ; mode [args] ; options
 * target : export name, "#<charId>" or "root"
 * modes  : frame F T          - outer frame F (1-based), global time T
 *          frames A B         - outer frames A..B, frame i rendered at time i
 *          time F N           - outer frame F at times 0..N-1 (nested clips animate)
 *          child F D          - child at depth D of outer frame F, all its frames (child matrix applied)
 *          childframes F D A B- like child but only child frames A..B
 * options: hide=1,3 (depths hidden in outer frame), rect=x1,y1,x2,y2 (pixels, fixed, no trim),
 *          notrim
 * Manifest line: name index width height anchorX anchorY zoom
 */
public class SwfRender {
    static SWF swf;
    static File outDir;
    static PrintWriter manifest;

    public static void main(String[] a) throws Exception {
        swf = new SWF(new BufferedInputStream(new FileInputStream(a[0])), false);
        swf.assignExportNamesToSymbols();
        outDir = new File(a[2]);
        outDir.mkdirs();
        manifest = new PrintWriter(new FileWriter(new File(a[3]), a.length > 4 && a[4].equals("append")));
        BufferedReader br = new BufferedReader(new FileReader(a[1]));
        String line;
        int jobs = 0;
        while ((line = br.readLine()) != null) {
            line = line.trim();
            if (line.isEmpty() || line.startsWith("#")) continue;
            try {
                runJob(line);
                jobs++;
            } catch (Exception ex) {
                System.err.println("FAILED: " + line + " -> " + ex);
                ex.printStackTrace();
            }
        }
        manifest.close();
        System.out.println("jobs done: " + jobs);
        System.exit(0);
    }

    static Timeline timelineOf(String target) {
        if (target.equals("root")) return swf.getTimeline();
        CharacterTag ct = target.startsWith("#") ? swf.getCharacter(Integer.parseInt(target.substring(1))) : swf.getCharacterByExportName(target);
        if (ct == null) throw new RuntimeException("no target " + target);
        if (ct instanceof Timelined) return ((Timelined) ct).getTimeline();
        throw new RuntimeException("not timelined " + target + " " + ct.getClass());
    }

    static void runJob(String line) throws Exception {
        String[] p = line.split(";");
        String name = p[0].trim();
        Timeline tl = timelineOf(p[1].trim());
        double zoom = Double.parseDouble(p[2].trim());
        String[] mode = p[3].trim().split("\\s+");
        Map<String, String> opt = new HashMap<>();
        if (p.length > 4) for (String o : p[4].trim().split("\\s+")) {
            if (o.isEmpty()) continue;
            String[] kv = o.split("=", 2);
            opt.put(kv[0], kv.length > 1 ? kv[1] : "1");
        }
        Set<Integer> hide = new HashSet<>();
        if (opt.containsKey("hide")) for (String s : opt.get("hide").split(",")) hide.add(Integer.parseInt(s));
        int idx = 0;
        switch (mode[0]) {
            case "frame": {
                int f = Integer.parseInt(mode[1]) - 1, t = Integer.parseInt(mode[2]);
                renderOuter(name, idx++, tl, f, t, zoom, hide, opt);
                break;
            }
            case "frames": {
                int fa = Integer.parseInt(mode[1]) - 1, fb = Integer.parseInt(mode[2]) - 1;
                if (fb < 0) fb = tl.getFrameCount() - 1;
                for (int f = fa; f <= fb; f++) renderOuter(name, idx++, tl, f, f, zoom, hide, opt);
                break;
            }
            case "time": {
                int f = Integer.parseInt(mode[1]) - 1, n = Integer.parseInt(mode[2]);
                for (int t = 0; t < n; t++) renderOuter(name, idx++, tl, f, t, zoom, hide, opt);
                break;
            }
            case "anim": {
                // outer frame F, nested clips animated over their combined period
                int f = Integer.parseInt(mode[1]) - 1;
                Frame fr = tl.getFrame(f);
                long period = 1;
                for (Map.Entry<Integer, DepthState> e : fr.layers.entrySet()) {
                    if (hide.contains(e.getKey())) continue;
                    DepthState ds = e.getValue();
                    if (ds.instanceName != null && hideNames(opt).contains(ds.instanceName)) continue;
                    period = lcm(period, nestedPeriod(ds.getCharacter(), 0));
                }
                if (period > 120) period = 120;
                for (int t = 0; t < period; t++) renderOuter(name, idx++, tl, f, t, zoom, hide, opt);
                break;
            }
            case "child":
            case "childframes": {
                int f = Integer.parseInt(mode[1]) - 1, d = Integer.parseInt(mode[2]);
                Frame fr = tl.getFrame(f);
                DepthState ds = fr.layers.get(d);
                if (ds == null) throw new RuntimeException("no depth " + d);
                CharacterTag c = ds.getCharacter();
                Timeline ctl = ((Timelined) c).getTimeline();
                Matrix m = new Matrix(ds.matrix);
                int a0 = 0, a1 = ctl.getFrameCount() - 1;
                if (mode[0].equals("childframes")) {
                    a0 = Integer.parseInt(mode[3]) - 1;
                    a1 = Integer.parseInt(mode[4]) - 1;
                }
                for (int cf = a0; cf <= a1; cf++) {
                    render(name, idx++, ctl, cf, cf, zoom, m, ds.colorTransForm, opt);
                }
                break;
            }
            default:
                throw new RuntimeException("mode " + mode[0]);
        }
    }

    static Set<String> hideNames(Map<String, String> opt) {
        Set<String> s = new HashSet<>();
        if (opt.containsKey("hidename")) s.addAll(Arrays.asList(opt.get("hidename").split(",")));
        return s;
    }

    static long gcd(long a, long b) { return b == 0 ? a : gcd(b, a % b); }
    static long lcm(long a, long b) { return a / gcd(a, b) * b; }

    static long nestedPeriod(CharacterTag c, int depth) {
        if (!(c instanceof DefineSpriteTag) || depth > 6) return 1;
        Timeline t = ((Timelined) c).getTimeline();
        long p = t.getFrameCount();
        for (int i = 0; i < t.getFrameCount(); i++)
            for (DepthState ds : t.getFrame(i).layers.values()) {
                long q = nestedPeriod(ds.getCharacter(), depth + 1);
                if (q > 1) p = lcm(p, q);
                if (p > 120) return 120;
            }
        return p;
    }

    static void renderOuter(String name, int idx, Timeline tl, int f, int t, double zoom, Set<Integer> hide, Map<String, String> opt) throws Exception {
        Frame fr = tl.getFrame(f);
        Map<Integer, DepthState> removed = new HashMap<>();
        for (int d : hide) {
            DepthState ds = fr.layers.remove(d);
            if (ds != null) removed.put(d, ds);
        }
        Set<String> hn = hideNames(opt);
        if (!hn.isEmpty()) for (Integer d : new ArrayList<>(fr.layers.keySet())) {
            DepthState ds = fr.layers.get(d);
            if (ds.instanceName != null && hn.contains(ds.instanceName)) removed.put(d, fr.layers.remove(d));
        }
        try {
            render(name, idx, tl, f, t, zoom, new Matrix(), null, opt);
        } finally {
            fr.layers.putAll(removed);
        }
    }

    static void render(String name, int idx, Timeline tl, int f, int t, double zoom, Matrix m, ColorTransform ct, Map<String, String> opt) throws Exception {
        RECT rect;
        boolean trim = !opt.containsKey("notrim");
        if (opt.containsKey("rect")) {
            String[] r = opt.get("rect").split(",");
            rect = new RECT((int) Math.round(Double.parseDouble(r[0]) * 20), (int) Math.round(Double.parseDouble(r[2]) * 20),
                    (int) Math.round(Double.parseDouble(r[1]) * 20), (int) Math.round(Double.parseDouble(r[3]) * 20));
            trim = false;
        } else {
            RECT r = tl.displayRect;
            if (tl.timelined instanceof BoundedTag) r = ((BoundedTag) tl.timelined).getRect();
            // transform bounds by m and add margin for strokes / nested animation overshoot
            java.awt.geom.Rectangle2D rr = m.transform(new java.awt.geom.Rectangle2D.Double(r.Xmin, r.Ymin, r.getWidth(), r.getHeight()));
            int margin = 20 * 60;
            rect = new RECT((int) Math.floor(rr.getMinX()) - margin, (int) Math.ceil(rr.getMaxX()) + margin,
                    (int) Math.floor(rr.getMinY()) - margin, (int) Math.ceil(rr.getMaxY()) + margin);
        }
        SerializableImage si = SWF.frameToImageGet(tl, f, t, null, 0, rect, m, ct, null, zoom, true, Timeline.DRAW_MODE_ALL);
        BufferedImage img = si.getBufferedImage();
        // registration point (0,0 in symbol space) in pixel coordinates of the full render
        double ax = -rect.Xmin / 20.0 * zoom;
        double ay = -rect.Ymin / 20.0 * zoom;
        int x0 = 0, y0 = 0, x1 = img.getWidth() - 1, y1 = img.getHeight() - 1;
        if (trim) {
            x0 = img.getWidth(); y0 = img.getHeight(); x1 = -1; y1 = -1;
            for (int y = 0; y < img.getHeight(); y++)
                for (int x = 0; x < img.getWidth(); x++) {
                    if (((img.getRGB(x, y) >>> 24) & 0xff) > 2) {
                        if (x < x0) x0 = x;
                        if (y < y0) y0 = y;
                        if (x > x1) x1 = x;
                        if (y > y1) y1 = y;
                    }
                }
            if (x1 < 0) { x0 = 0; y0 = 0; x1 = 0; y1 = 0; }
        }
        BufferedImage out = new BufferedImage(x1 - x0 + 1, y1 - y0 + 1, BufferedImage.TYPE_INT_ARGB);
        for (int y = y0; y <= y1; y++)
            for (int x = x0; x <= x1; x++) {
                int argb = img.getRGB(x, y);
                out.setRGB(x - x0, y - y0, argb);
            }
        String fn = name + "_" + idx + ".png";
        ImageIO.write(out, "png", new File(outDir, fn));
        manifest.printf(Locale.US, "%s %d %d %d %.3f %.3f %.3f%n", name, idx, out.getWidth(), out.getHeight(), ax - x0, ay - y0, zoom);
        manifest.flush();
    }
}
