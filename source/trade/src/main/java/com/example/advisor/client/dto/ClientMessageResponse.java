package com.example.advisor.client.dto;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Data
public class ClientMessageResponse {

    private String id;
    private String category;
    private String categoryLabel;
    private String title;
    private String summary;
    private String content;
    private LocalDateTime createdAt;
    private Boolean unread;
    private String priority;
    private String priorityLabel;
    private String relatedType;
    private Long relatedId;
    private String actionText;
    private String actionPath;
    private List<MessageDetailRow> details = new ArrayList<>();

    @Data
    public static class MessageDetailRow {
        private String label;
        private String value;
    }
}
