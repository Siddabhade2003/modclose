import com.example.dpd1.Dpd1FileName;
import com.example.dpd1.ProcessedFiles;
import com.example.dpd1.logs.LogArchive;
import java.nio.file.*;
import java.util.*;
public class DateSmoke {
  static int checks;
  static void check(boolean ok) {checks++; if(!ok)throw new AssertionError("check "+checks);}
  public static void main(String[] args)throws Exception {
    String[] valid={"08DPD1UX.01092026","08DPD1UX 1Sep2026","08DPD1UX 01Sep2026","08DPD1UX 1SEP2026","08DPD1UX  1sep2026","08DPD1UX 23Oct2026","08DPD1UX 29Feb2024","08DPD1UX.29022024","08DPD1UX 31Dec9999"};
    String[] dates={"20260901","20260901","20260901","20260901","20260901","20261023","20240229","20240229","99991231"};
    for(int i=0;i<valid.length;i++){check(Dpd1FileName.isValid(valid[i]));check(Dpd1FileName.accountDate(valid[i]).equals(dates[i]));}
    for(String s:new String[]{"08DPD1UX 31Feb2026","08DPD1UX.31022026","08DPD1UX 29Feb2026","08DPD1UX 0Sep2026","08DPD1UX 1Foo2026","08DPD1UX 1September2026","08DPD1UX 1Sep2026.txt","08DPD1UX 1Sep2026-processed","08DPD1UX.00092026","08DPD1UX.01132026","08DPD1UX.01090999","08DPD1UX.01092026\n","08DPD1UX 1Sep2026 ","08DPD1UX 001Sep2026","08DPD1UX (7) 23"})check(!Dpd1FileName.isValid(s));
    String[] names={valid[0],valid[1]};String[] archived={"08DPD1UX-processed.01092026","08DPD1UX 1Sep2026-processed"};
    Path root=Files.createTempDirectory("dpd1-date-smoke"); Path inbox=Files.createDirectory(root.resolve("inbox"));Path processed=Files.createDirectory(root.resolve("processed"));
    for(int i=0;i<names.length;i++){check(ProcessedFiles.processedName(names[i]).equals(archived[i]));Path input=inbox.resolve(names[i]);Path target=processed.resolve(archived[i]);Files.writeString(input,"first");LogArchive.move(input,processed);check(!Files.exists(input)&&Files.readString(target).equals("first"));Files.writeString(input,"changed");LogArchive.move(input,processed);check(!Files.exists(input)&&Files.readString(target).equals("changed"));Files.writeString(input,"changed");LogArchive.move(input,processed);check(!Files.exists(input)&&Files.readString(target).equals("changed"));}
    check(Files.list(processed).count()==2);
    try(var paths=Files.walk(root)){for(Path p:paths.sorted(Comparator.reverseOrder()).toList())Files.delete(p);}
    System.out.println("Passed "+checks+" filename/date/archive checks");
  }
}
