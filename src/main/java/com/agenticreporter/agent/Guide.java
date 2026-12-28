package com.agenticreporter.agent;

import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.stream.Collectors;

/**
 * The fixed part of the guide for the model (docs/ARCHITECTURE.md, "The guide"). It has four variants, because free SQL can be on or off
 * and a user may see costs or not. Within one variant it is the same for every business, so the provider can cache it.
 * <p>A line that begins with [sql], [no sql], [costs] or [no costs] belongs only to these variants.
 */
@Component
public class Guide {

    private static final int VERSION_LENGTH = 12;

    private final String core;
    private final BusinessPack pack;

    Guide(BusinessPack pack) {
        this.core = read("guide/guide.md");
        this.pack = pack;
    }

    public String fixedPart(boolean sql, boolean costs) {
        String all = core.replace("<<role>>", pack.role()).replace("<<reports>>", String.join(", ", pack.reportNames(costs))).replace("<<data>>", pack.dataGuide().strip());
        List<String> otherVariants = List.of(sql ? "[no sql]" : "[sql]", costs ? "[no costs]" : "[costs]");
        String thisSql = sql ? "[sql]" : "[no sql]";
        String thisCosts = costs ? "[costs]" : "[no costs]";
        return all.lines().filter(line -> otherVariants.stream().noneMatch(line::startsWith))
                .map(line -> withoutMark(withoutMark(line, thisSql), thisCosts))
                .collect(Collectors.joining("\n"));
    }

    /** Changes with every change of the text. It is stored with every run. */
    public String version(boolean sql, boolean costs) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(fixedPart(sql, costs).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash).substring(0, VERSION_LENGTH);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String withoutMark(String line, String mark) {
        return line.startsWith(mark) ? line.substring(mark.length()).replaceFirst("^ ", "") : line;
    }

    public static String read(String path) {
        try {
            return new ClassPathResource(path).getContentAsString(StandardCharsets.UTF_8).replace("\r\n", "\n");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
