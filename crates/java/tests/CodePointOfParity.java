import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class CodePointOfParity {
    static void print(String name) {
        String result;
        try {
            result = Integer.toHexString(Character.codePointOf(name));
        } catch (IllegalArgumentException e) {
            result = "error";
        }
        System.out.println(name + "\t" + result);
    }

    public static void main(String[] args) {
        List<String> names = new ArrayList<>(List.of("LATIN SMALL LETTER A", "latin small letter a", " SNOWMAN ", "Snowman", "CJK UNIFIED IDEOGRAPHS 4E00",
            "cjk unified ideographs 4e00", "CJK UNIFIED IDEOGRAPHS 04E00", "CJK UNIFIED IDEOGRAPHS +4E00", "HANGUL SYLLABLES AC00", "PRIVATE USE AREA E000",
            "NULL", "SPACE", "HIGH SURROGATES D800", "NOT A NAME", "LATIN SMALL LETTER A 61", "BASIC LATIN 61", "-1", "", " ", "ZERO WIDTH SPACE",
            "SUPPLEMENTARY PRIVATE USE AREA-A F0000", "TANGUT 17000", "TANGUT COMPONENTS 18800", "CJK UNIFIED IDEOGRAPHS EXTENSION B 20000",
            "BASIC LATIN 378", "GREEK AND COPTIC 378", "LATIN CAPITAL LETTER A WITH GRAVE", "LINE FEED", "LF", "BYTE ORDER MARK", "CJK UNIFIED IDEOGRAPHS 110000"));
        for (int codePoint = 0; codePoint <= Character.MAX_CODE_POINT; codePoint += 211) {
            String name = Character.getName(codePoint);
            if (name != null) {
                names.add(name);
                names.add(name.toLowerCase(Locale.ROOT));
                names.add(name + "X");
            }
        }
        for (String name : names) {
            print(name);
        }
    }
}
