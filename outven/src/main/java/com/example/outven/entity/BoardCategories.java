package com.example.outven.entity;

import java.util.List;

public final class BoardCategories {
    private BoardCategories() { }

    public static String canonical(String category) {
        return switch (category) {
            case "자유게시판" -> "자유 게시판";
            case "팬아트/카툰 게시판" -> "이미지게시판";
            default -> category;
        };
    }

    public static List<String> storedNames(String category) {
        return switch (canonical(category)) {
            case "자유 게시판" -> List.of("자유 게시판", "자유게시판");
            case "이미지게시판" -> List.of("이미지게시판", "팬아트/카툰 게시판");
            default -> List.of(category);
        };
    }
}
