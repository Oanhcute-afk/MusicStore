package vn.edu.iuh.musicstore.dto;

public record ReviewRequest(Long orderItemId, Integer rating, String content, String imageUrl) {}
