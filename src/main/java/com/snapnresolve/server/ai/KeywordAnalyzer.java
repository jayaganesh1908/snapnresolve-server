package com.snapnresolve.server.ai;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Component;

import com.snapnresolve.server.complaint.Complaint;

/**
 * The backup "AI": simple keyword rules, used only when the Python AI service
 * cannot be reached. (The same rules the app used with its fake data.)
 * Results from here are marked ai_source = "keyword".
 */
@Component
public class KeywordAnalyzer {

    private static final Map<String, List<String>> CATEGORY_WORDS = new LinkedHashMap<>();

    static {
        CATEGORY_WORDS.put("Electrical", List.of("fan", "light", "switch", "wire", "socket", "ac", "bulb", "tube",
                "power", "spark", "shock", "short circuit", "switchboard", "plug", "fuse"));
        CATEGORY_WORDS.put("Plumbing", List.of("tap", "water", "pipe", "leak", "flush", "cooler", "sink", "drain",
                "flood", "basin", "tank"));
        CATEGORY_WORDS.put("IT Hardware", List.of("computer", "wifi", "wi-fi", "projector", "printer", "monitor",
                "internet", "router", "lan", "keyboard", "pc", "mouse", "cctv"));
        CATEGORY_WORDS.put("Sanitation", List.of("dirty", "garbage", "smell", "dustbin", "clean", "washroom", "toilet",
                "trash", "stink", "overflow", "rats", "mosquito"));
    }

    private static final List<String> HIGH_WORDS = List.of("spark", "shock", "fire", "smoke", "exposed wire", "flood",
            "falling", "broken glass", "short circuit", "burning", "electrocute", "burst", "collapsed", "stuck");
    private static final List<String> MEDIUM_WORDS = List.of("leak", "slippery", "broken", "not working", "dirty",
            "smell", "overflow", "no water", "no power", "jammed", "cracked", "damaged", "wobbling", "days");

    private static final Set<String> GENERIC = Set.of("the", "and", "for", "not", "working", "room", "floor",
            "near", "very", "since", "please", "fix", "has", "have", "with", "from", "this", "that", "are", "was");

    public Analysis analyze(String description, String spot, List<Complaint> candidates) {
        String text = (description + " " + (spot == null ? "" : spot)).toLowerCase(Locale.ROOT);

        // department: the list with the most matching words wins
        String category = "Maintenance";
        List<String> categoryHits = List.of();
        for (Map.Entry<String, List<String>> e : CATEGORY_WORDS.entrySet()) {
            List<String> hits = e.getValue().stream().filter(text::contains).toList();
            if (hits.size() > categoryHits.size()) {
                category = e.getKey();
                categoryHits = hits;
            }
        }
        double confidence = categoryHits.isEmpty() ? 0.5 : Math.min(0.9, 0.6 + categoryHits.size() * 0.1);

        // urgency
        List<String> reasons = new ArrayList<>();
        List<String> high = HIGH_WORDS.stream().filter(text::contains).toList();
        List<String> medium = MEDIUM_WORDS.stream().filter(text::contains).toList();
        String urgency;
        int score;
        if (!high.isEmpty()) {
            urgency = "High";
            score = Math.min(98, 86 + high.size() * 4);
            reasons.add("Safety words found: \"" + String.join(", ", high) + "\" - always treated as High urgency");
        } else if (!medium.isEmpty()) {
            urgency = "Medium";
            score = Math.min(76, 56 + medium.size() * 6);
            reasons.add("Medium urgency because of: \"" + String.join(", ", medium) + "\"");
        } else {
            urgency = "Low";
            score = 35;
            reasons.add("Low urgency (no safety or breakdown words found)");
        }
        if (categoryHits.isEmpty()) {
            reasons.add("Sent to Maintenance - no clear department words");
        } else {
            reasons.add("Sent to " + category + " because of: \""
                    + String.join(", ", categoryHits.subList(0, Math.min(3, categoryHits.size()))) + "\"");
        }
        reasons.add("Checked with keyword rules because the AI service was not available");

        // duplicate: an open complaint in the same department that shares most of the important words
        Long duplicateId = null;
        Double similarity = null;
        Set<String> mine = words(text);
        for (Complaint c : candidates) {
            if (!category.equals(c.getCategory()) || mine.isEmpty()) {
                continue;
            }
            Set<String> theirs = words(c.getDescription() + " " + (c.getSpot() == null ? "" : c.getSpot()));
            Set<String> common = new HashSet<>(mine);
            common.retainAll(theirs);
            double ratio = (double) common.size() / mine.size();
            if (ratio >= 0.5 && (similarity == null || ratio > similarity)) {
                duplicateId = c.getId();
                similarity = Math.round(ratio * 100) / 100.0;
            }
        }
        return new Analysis(category, confidence, urgency, score, reasons, "keyword", duplicateId, similarity);
    }

    private static Set<String> words(String text) {
        Set<String> out = new HashSet<>();
        Arrays.stream(text.toLowerCase(Locale.ROOT).split("[^a-z0-9]+"))
                .filter(w -> w.length() > 2 && !GENERIC.contains(w))
                .forEach(out::add);
        return out;
    }
}
