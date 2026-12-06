package com.chmsts.enums;

import lombok.Getter;

/** 健康/观察记录类型 */
@Getter
public enum HealthRecordType {

    ROUTINE("例行观察"),
    QUARANTINE("隔离观察"),
    ABNORMAL("异常状况");

    private final String label;

    HealthRecordType(String label) {
        this.label = label;
    }
}
