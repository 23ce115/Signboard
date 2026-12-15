package com.signboard;

import com.signboard.common.Slugs;
import com.signboard.storage.FileInspector;
import com.signboard.storage.FileKind;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

class FileInspectorTest {

    @Test
    void detectsRealImagesAndRejectsRenamedFiles() {
        byte[] png = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0};
        byte[] jpg = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0};
        assertEquals(FileKind.PNG, FileInspector.detect("photo.PNG", png));
        assertEquals(FileKind.JPG, FileInspector.detect("photo.jpeg", jpg));
        assertNull(FileInspector.detect("photo.jpg", png), "PNG bytes named .jpg");
        assertNull(FileInspector.detect("virus.exe", png));
        assertNull(FileInspector.detect("menu.pdf", "hello".getBytes()));
    }

    @Test
    void textFilesMustBeUtf8WithoutNulBytes() {
        assertEquals(FileKind.CSV, FileInspector.detect("menu.csv", "Item,Price\nTea,2.50".getBytes(StandardCharsets.UTF_8)));
        assertNull(FileInspector.detect("menu.txt", new byte[]{'a', 0, 'b'}));
    }

    @Test
    void sanitisesFileNames() {
        assertEquals("Menu_Ete_2.jpg", FileInspector.sanitize("../../Menu Été (2).JPEG", FileKind.JPG));
        assertEquals("file.png", FileInspector.sanitize("../...png", FileKind.PNG));
        assertEquals("passwd.txt", FileInspector.sanitize("C:\\etc\\passwd", FileKind.TXT));
    }

    @Test
    void slugs() {
        assertEquals("cafe-rose-sao-paulo", Slugs.slugify("Café Rosé", "São Paulo"));
        assertEquals("site", Slugs.slugify("!!!", ""));
        assertEquals("joes-cafe-leeds", Slugs.slugify("Joe’s Café", "Leeds"));
    }
}
