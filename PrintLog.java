import java.nio.file.Files;
import java.nio.file.Paths;

public class PrintLog {
    public static void main(String[] args) throws Exception {
        Files.lines(Paths.get("mvn_log.txt"))
            .filter(l -> l.contains("[ERROR]"))
            .limit(30)
            .forEach(System.out::println);
    }
}
