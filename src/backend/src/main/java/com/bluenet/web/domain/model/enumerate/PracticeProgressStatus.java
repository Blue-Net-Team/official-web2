package com.bluenet.web.domain.model.enumerate;

import io.github.ivencn.infra.web.enumx.ValueEnum;
import lombok.Getter;

@Getter
public enum PracticeProgressStatus implements ValueEnum {
    NOT_SUBMITTED("NOT_SUBMITTED", "未提交"),
    ATTEMPTED("ATTEMPTED", "未通过"),
    ACCEPTED("ACCEPTED", "已通过");

    private final String value;
    private final String description;

    PracticeProgressStatus(String value, String description) {
        this.value = value;
        this.description = description;
    }
}
