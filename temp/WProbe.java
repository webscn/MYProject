import java.nio.file.*;
public class WProbe {
  public static void main(String[] a) throws Exception {
    for (String p : a) {
      Path path = Paths.get(p);
      System.out.println(p + " exists=" + Files.exists(path) + " writable=" + Files.isWritable(path));
      Path tmp = path.resolve("__.probe");
      try { Files.writeString(tmp, "x"); Files.delete(tmp); System.out.println("  real write OK"); }
      catch (Exception e) { System.out.println("  real write FAIL " + e); }
    }
  }
}
