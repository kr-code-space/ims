package com.ims.dto;

import java.util.List;

public record DeletionCheckResponse(
        Long id,
        String identifier,
        String fullName,
        boolean active,
        boolean canDelete,
        List<String> blockingCategories,
        String message
) {
}
