import com.jpexs.decompiler.flash.SWF;
import com.jpexs.decompiler.flash.tags.base.*;
import com.jpexs.decompiler.flash.timeline.*;
import java.io.*;
public class RootDump {
  public static void main(String[] a) throws Exception {
    SWF swf = new SWF(new BufferedInputStream(new FileInputStream(a[0])), false);
    swf.assignExportNamesToSymbols();
    Timeline tl = a.length>2 ? ((Timelined)(a[2].startsWith("#") ? swf.getCharacter(Integer.parseInt(a[2].substring(1))) : swf.getCharacterByExportName(a[2]))).getTimeline() : swf.getTimeline();
    int from = Integer.parseInt(a[1].split("-")[0]), to = Integer.parseInt(a[1].split("-")[1]);
    for (int f = from-1; f < Math.min(to, tl.getFrameCount()); f++) {
      Frame fr = tl.getFrame(f);
      System.out.println("FRAME " + (f+1));
      for (DepthState ds : fr.layers.values()) {
        CharacterTag c = ds.getCharacter();
        String t = c==null?"?":c.getClass().getSimpleName();
        String exp = swf.getExportName(ds.characterId);
        com.jpexs.decompiler.flash.types.MATRIX m = ds.matrix;
        System.out.printf("  d%d id=%d %s %s%s tx=%.1f ty=%.1f sx=%.3f sy=%.3f%s%n", ds.depth, ds.characterId, t, ds.instanceName==null?"":"'"+ds.instanceName+"'", exp==null?"":" exp="+exp,
          m==null?0:m.translateX/20.0, m==null?0:m.translateY/20.0, m==null||!m.hasScale?1:m.getScaleXFloat(), m==null||!m.hasScale?1:m.getScaleYFloat(), ds.clipDepth>0?" MASK->"+ds.clipDepth:"");
      }
    }
    System.exit(0);
  }
}
