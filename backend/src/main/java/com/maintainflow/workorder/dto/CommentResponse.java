package com.maintainflow.workorder.dto;

import java.time.LocalDateTime;

import com.maintainflow.user.Role;
import com.maintainflow.workorder.Comment;

public record CommentResponse(Long id, Long authorId, String authorName, Role authorRole, String text,
                              LocalDateTime createdAt) {

    public static CommentResponse from(Comment c) {
        return new CommentResponse(c.getId(), c.getAuthor().getId(), c.getAuthor().getFullName(),
                c.getAuthor().getRole(), c.getText(), c.getCreatedAt());
    }
}
