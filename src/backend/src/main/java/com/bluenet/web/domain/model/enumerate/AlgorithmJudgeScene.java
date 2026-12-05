package com.bluenet.web.domain.model.enumerate;

import io.github.ivencn.infra.web.enumx.ValueEnum;
import lombok.Getter;

@Getter
public enum AlgorithmJudgeScene implements ValueEnum {
    ASSESSMENT("ASSESSMENT", "考核判题"),
    PRACTICE("PRACTICE", "练习判题");

    private final String value;
    private final String description;

    AlgorithmJudgeScene(String value, String description) {
        this.value = value;
        this.description = description;
    }
}
