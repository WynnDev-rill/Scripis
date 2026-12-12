package dev.scripis;

import java.io.*;
import java.util.zip.ZipFile;
import org.junit.*;
import static org.junit.Assert.*;
import net.lingala.zip4j.model.ZipParameters;
import net.lingala.zip4j.model.enums.EncryptionMethod;

public class LockedZipTest {
    @Rule public org.junit.rules.TemporaryFolder folder = new org.junit.rules.TemporaryFolder();

    @Test public void aes() throws Exception { verify(EncryptionMethod.AES); }
    @Test public void classic() throws Exception { verify(EncryptionMethod.ZIP_STANDARD); }

    private void verify(EncryptionMethod method) throws Exception {
        File source = new File(folder.getRoot(), "source.zip");
        File output = folder.newFile();
        byte[] payload = {1,2,3};
        try (var zip = new net.lingala.zip4j.ZipFile(source, "contoh".toCharArray())) {
            var options = new ZipParameters();
            options.setEncryptFiles(true);
            options.setEncryptionMethod(method);
            options.setFileNameInZip("Art/demo");
            zip.addStream(new ByteArrayInputStream(payload), options);
        }
        assertThrows(LockedZip.PasswordRequired.class, () -> LockedZip.normalize(source, output, null));
        assertThrows(LockedZip.PasswordRequired.class, () -> LockedZip.normalize(source, output, "salah".toCharArray()));
        LockedZip.normalize(source, output, "contoh".toCharArray());
        try (var zip = new ZipFile(output)) {
            assertArrayEquals(payload, zip.getInputStream(zip.getEntry("files/dragon2017/assets/Art/demo")).readAllBytes());
        }
    }
}
