import com.jpexs.decompiler.flash.SWF;
import com.jpexs.decompiler.flash.tags.*;
import com.jpexs.decompiler.flash.tags.base.*;
import com.jpexs.decompiler.flash.timeline.*;
import com.jpexs.decompiler.flash.types.*;
import java.io.*;
import java.util.*;

/**
 * Dumps exported symbols (linkage names) with frame counts, bounds and the
 * per-frame display list (depth -> character, instance name, child frame count).
 * Usage: java SwfInventory <swf> <out.txt>
 */
public class SwfInventory {
    public static void main(String[] a) throws Exception {
        SWF swf = new SWF(new BufferedInputStream(new FileInputStream(a[0])), false);
        swf.assignExportNamesToSymbols();
        PrintWriter out = new PrintWriter(new FileWriter(a[1]));
        Map<Integer, CharacterTag> chars = swf.getCharacters(false);
        for (Map.Entry<Integer, CharacterTag> e : chars.entrySet()) {
            CharacterTag ct = e.getValue();
            String exp = swf.getExportName(e.getKey());
            String type = ct.getClass().getSimpleName();
            StringBuilder sb = new StringBuilder();
            sb.append("CHAR ").append(e.getKey()).append(' ').append(type).append(" export=").append(exp);
            if (ct instanceof BoundedTag) {
                RECT r = ((BoundedTag) ct).getRect();
                if (r != null) sb.append(String.format(" rect=[%.2f,%.2f,%.2f,%.2f]", r.Xmin / 20.0, r.Ymin / 20.0, r.Xmax / 20.0, r.Ymax / 20.0));
            }
            if (ct instanceof DefineSpriteTag) {
                DefineSpriteTag sp = (DefineSpriteTag) ct;
                Timeline tl = sp.getTimeline();
                sb.append(" frames=").append(tl.getFrameCount());
                out.println(sb);
                for (int f = 0; f < tl.getFrameCount(); f++) {
                    Frame fr = tl.getFrame(f);
                    StringBuilder fb = new StringBuilder("   f" + (f + 1) + (fr.labels.isEmpty() ? "" : " labels=" + fr.labels) + (fr.actions.isEmpty() ? "" : " [AS]") + (fr.sounds.isEmpty() ? "" : " sounds=" + fr.sounds) + ":");
                    for (DepthState ds : fr.layers.values()) {
                        CharacterTag c = ds.getCharacter();
                        int cf = (c instanceof DefineSpriteTag) ? ((DefineSpriteTag) c).getTimeline().getFrameCount() : 0;
                        fb.append(" d").append(ds.depth).append("=").append(ds.characterId);
                        if (ds.instanceName != null) fb.append("'").append(ds.instanceName).append("'");
                        if (cf > 1) fb.append("(").append(cf).append("f)");
                        if (ds.clipDepth > 0) fb.append("{mask->").append(ds.clipDepth).append("}");
                        if (ds.colorTransForm != null) fb.append("{ct}");
                    }
                    out.println(fb);
                }
            } else if (ct instanceof DefineSoundTag) {
                DefineSoundTag s = (DefineSoundTag) ct;
                sb.append(" fmt=").append(s.soundFormat).append(" rate=").append(s.soundRate).append(" stereo=").append(s.soundType).append(" samples=").append(s.soundSampleCount);
                out.println(sb);
            } else {
                out.println(sb);
            }
        }
        out.close();
        System.out.println("done " + chars.size());
    }
}
