package com.ontology.admin.auth.domain.model.shared;

/** 三员作用域（本体 DutyScope 枚举，A16 分层互斥的依据） */
public enum DutyScope {
    PLATFORM,   // 平台层：静态互斥，必须由 3 个不同自然人担任
    TENANT      // 租户层：动态互斥，允许兼任但单会话单履职身份
}
