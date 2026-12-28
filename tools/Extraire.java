import java.util.zip.ZipFile;
import java.nio.file.*;
import org.tukaani.xz.XZInputStream;

class Extraire {
    public static void main(String[] args) throws Exception {
        try (var zip = new ZipFile("localdb/pg.jar");
             var flux = new XZInputStream(zip.getInputStream(zip.getEntry("postgres-windows-x86_64.txz")))) {
            Files.copy(flux, Path.of("localdb/pg.tar"), StandardCopyOption.REPLACE_EXISTING);
        }
    }
}
