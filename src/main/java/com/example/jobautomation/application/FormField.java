package com.example.jobautomation.application;

import java.util.List;

public record FormField(
        int index,
        String label,
        String type,
        boolean required,
        String currentValue,
        List<FormOption> options
) {
}
