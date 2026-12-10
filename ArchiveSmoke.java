import com.example.dpd1.logs.LogArchive;
import java.nio.file.*;
import java.io.IOException;
public class ArchiveSmoke {
 static int n;
 static void check(boolean b) { if (!b) throw new AssertionError("check "+(n+1)); n++; }
 static Path put(Path root,String name,String data) throws IOException {return Files.writeString(root.resolve(name),data);}
 public static void main(String[] args) throws Exception {
  Path r=Files.createTempDirectory("archive-smoke"), i=Files.createDirectory(r.resolve("inbox")), p=r.resolve("processed");
  String name="08DPD1UX 1Sep2026", b=name+"-processed";
  Path a=LogArchive.movePreservingVersions(put(i,name,"A"),p); check(a.getFileName().toString().equals(b)); check(!Files.exists(i.resolve(name)));
  Path c=LogArchive.movePreservingVersions(put(i,name,"B"),p); check(c.getFileName().toString().equals(b+"-v2")); check(Files.readString(a).equals("A")); check(Files.readString(c).equals("B"));
  Path d=LogArchive.movePreservingVersions(put(i,name,"C"),p); check(d.getFileName().toString().equals(b+"-v3")); check(Files.readString(a).equals("A")&&Files.readString(c).equals("B")&&Files.readString(d).equals("C"));
  check(LogArchive.movePreservingVersions(put(i,name,"C"),p).equals(d)); check(!Files.exists(i.resolve(name)));
  check(LogArchive.movePreservingVersions(put(i,name,"A"),p).equals(a)); check(!Files.exists(p.resolve(b+"-v4")));
  String old="08DPD1UX.01092026";
  check(LogArchive.movePreservingVersions(put(i,old,"X"),p).getFileName().toString().equals("08DPD1UX-processed.01092026"));
  check(LogArchive.movePreservingVersions(put(i,old,"Y"),p).getFileName().toString().equals("08DPD1UX-processed-v2.01092026"));
  Files.createDirectory(p.resolve(b+"-v4")); Path f=put(i,name,"D"); try{LogArchive.movePreservingVersions(f,p); throw new AssertionError();}catch(IOException expected){check(Files.readString(f).equals("D"));check(Files.readString(a).equals("A"));}
  // Existing non-DPD1 callers retain their previous replacement policy.
  LogArchive.move(put(i,"log.csv","1"),p);LogArchive.move(put(i,"log.csv","2"),p);check(Files.readString(p.resolve("log-processed.csv")).equals("2"));
  System.out.println("Passed "+n+" checks");
 }
}
