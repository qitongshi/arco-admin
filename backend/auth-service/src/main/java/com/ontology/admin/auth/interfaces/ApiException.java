package com.ontology.admin.auth.interfaces;

import com.ontology.admin.common.domain.DomainErrorMapping;

/** 接口层异常载体：携带公理编号与 HTTP 语义，供 Step 4 的全局异常处理器直接序列化 */
public final class ApiException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final DomainErrorMapping.HttpError error;

    public ApiException(DomainErrorMapping.HttpError error) {
        super(error.message());
        this.error = error;
    }

    public DomainErrorMapping.HttpError error() { return error; }
}
