package com.yesilim.agent.analysis;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** LLM'in sonuç değerlendirmesi: adım başına yorum ve genel özet. Yapılmadıysa {@link #NONE}. */
public record Analysis(List<Review> reviews, String summary) {

    public static final Analysis NONE = new Analysis(List.of(), "");

    public Analysis {
        reviews = List.copyOf(reviews);
    }

    public Map<String, Review> byRef() {
        return reviews.stream().collect(Collectors.toMap(Review::ref, Function.identity(), (a, b) -> a));
    }
}
