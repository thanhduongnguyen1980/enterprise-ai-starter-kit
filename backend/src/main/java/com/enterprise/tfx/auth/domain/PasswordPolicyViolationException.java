package com.enterprise.tfx.auth.domain;

import com.enterprise.tfx.common.api.DomainException;
import com.enterprise.tfx.common.api.FieldValidationError;
import java.util.List;
import org.springframework.http.HttpStatus;

public class PasswordPolicyViolationException extends DomainException {

    public PasswordPolicyViolationException(String detail, List<FieldValidationError> errors) {
        super(HttpStatus.UNPROCESSABLE_ENTITY, AuthErrorCode.PASSWORD_POLICY_VIOLATION, detail, errors);
    }
}
