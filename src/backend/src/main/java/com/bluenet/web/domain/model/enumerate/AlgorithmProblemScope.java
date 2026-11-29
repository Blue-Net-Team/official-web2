package com.bluenet.web.domain.model.enumerate;

import io.github.ivencn.infra.web.enumx.ValueEnum;
import lombok.Getter;

@Getter
public enum AlgorithmProblemScope implements ValueEnum {
    PRIVATE("PRIVATE", "考核私有"),
    BANK("BANK", "公共题库");

    private final String value;
    private final String description;

    AlgorithmProblemScope(String value, String description) {
        this.value = value;
        this.description = description;
    }
}
