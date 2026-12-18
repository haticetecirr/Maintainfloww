package com.maintainflow.workorder.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** A comment on a fault report (FR-10). */
public record CommentRequest(@NotBlank @Size(max = 1000) String text) {
}
