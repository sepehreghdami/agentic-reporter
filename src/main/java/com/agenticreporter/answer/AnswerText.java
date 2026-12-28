package com.agenticreporter.answer;

import com.agenticreporter.results.StoredResult;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Turns the text of the model into blocks: its places {{table:r1}} and {{chart:c1}} get the real tables and charts. */
public final class AnswerText {

    private static final Pattern PLACE = Pattern.compile("\\{\\{\\s*(table|chart)\\s*:\\s*(\\w+)\\s*}}");
    private static final Pattern IMAGE_OR_LINK = Pattern.compile("!?\\[([^\\]]*)]\\([^)]*\\)");
    private static final Pattern LINK_DEFINITION = Pattern.compile("(?m)^\\s*\\[[^\\]]+]:\\s*\\S+.*$");
    private static final Pattern HTML = Pattern.compile("<[!/?a-zA-Z][^>]*>?");
    private static final Pattern ADDRESS = Pattern.compile("(?i)\\b(?:https?|ftp|javascript|data|mailto):\\S+|\\bwww\\.\\S+");

    private AnswerText() {
    }

    public static List<Block> toBlocks(String text, Map<String, StoredResult> results, Map<String, Block.Chart> charts) {
        List<Block> blocks = new ArrayList<>();
        Matcher place = PLACE.matcher(text);
        int position = 0;
        while (place.find()) {
            addText(blocks, text.substring(position, place.start()));
            String id = place.group(2);
            if (place.group(1).equals("table") && results.containsKey(id)) {
                blocks.add(table(results.get(id)));
            } else if (place.group(1).equals("chart") && charts.containsKey(id)) {
                blocks.add(charts.get(id));
            }
            position = place.end();
        }
        addText(blocks, text.substring(position));
        return blocks;
    }

    public static Block.Table table(StoredResult result) {
        return new Block.Table(result.id(), result.title(), result.rows().size(), result.complete(), result.columns());
    }

    private static void addText(List<Block> blocks, String text) {
        String clean = clean(text);
        if (!clean.isBlank()) {
            blocks.add(new Block.Text(clean));
        }
    }

    /**
     * Texts from the database can stand in an answer, and somebody may have written an address into the name of a product.
     * An image would send data to that address as soon as the page shows it (docs/ARCHITECTURE.md, "Security").
     */
    static String clean(String markdown) {
        String text = IMAGE_OR_LINK.matcher(markdown).replaceAll("$1");
        text = LINK_DEFINITION.matcher(text).replaceAll("");
        text = HTML.matcher(text).replaceAll("");
        text = ADDRESS.matcher(text).replaceAll("");
        return text.replace("<", "&lt;").strip();
    }
}
