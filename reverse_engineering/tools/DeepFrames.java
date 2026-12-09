import com.jpexs.decompiler.flash.SWF;
import com.jpexs.decompiler.flash.tags.base.*;
import com.jpexs.decompiler.flash.tags.*;
import com.jpexs.decompiler.flash.timeline.*;
import java.io.*; import java.util.*;
public class DeepFrames {
  static Set<Integer> counts(CharacterTag c, int depth) {
    Set<Integer> s = new TreeSet<>();
    if (!(c instanceof DefineSpriteTag) || depth > 8) return s;
    Timeline tl = ((DefineSpriteTag)c).getTimeline();
    if (depth > 0 && tl.getFrameCount() > 1) s.add(tl.getFrameCount());
    Set<Integer> seen = new HashSet<>();
    for (Frame f : tl.getFrames()) for (DepthState ds : f.layers.values()) if (seen.add(ds.characterId)) s.addAll(counts(ds.getCharacter(), depth+1));
    return s;
  }
  public static void main(String[] a) throws Exception {
    SWF swf = new SWF(new BufferedInputStream(new FileInputStream(a[0])), false);
    swf.assignExportNamesToSymbols();
    for (int i = 1; i < a.length; i++) {
      CharacterTag c = swf.getCharacterByExportName(a[i]);
      System.out.println(a[i] + " " + counts(c, 0));
    }
    System.exit(0);
  }
}
