package com.enterprise.tfx.fxdeal.domain;

import com.enterprise.tfx.common.api.DomainErrorCategory;
import com.enterprise.tfx.common.api.DomainException;
import com.enterprise.tfx.common.api.FieldValidationError;
import java.util.List;

public class FxDealException extends DomainException {

    public FxDealException(DomainErrorCategory category, FxDealErrorCode errorCode, String detail) {
        super(category, errorCode, detail);
    }

    public FxDealException(
            DomainErrorCategory category,
            FxDealErrorCode errorCode,
            String detail,
            List<FieldValidationError> errors
    ) {
        super(category, errorCode, detail, errors);
    }
}
