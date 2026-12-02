package com.example.cardpayment.cardapplication.web;

import static com.example.cardpayment.cardapplication.web.OperationInputRules.REASON_MAX_LENGTH;
import static com.example.cardpayment.cardapplication.web.OperationInputRules.checkStaffName;
import static com.example.cardpayment.cardapplication.web.OperationInputRules.checkVersion;
import static com.example.cardpayment.cardapplication.web.OperationInputRules.length;
import static com.example.cardpayment.common.web.InputRules.strip;

import com.example.cardpayment.common.web.InputValidationException;
import com.example.cardpayment.common.web.InputValidationException.FieldError;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Component;

/**
 * 差し戻しの入力を確かめる（data-model.md 8.3、contracts 7 のメッセージの一覧）。DB は読まない。 誤りは staffName → correctionReason
 * → version の順で、すべて一度に返す。メッセージに入力の値を入れない（research.md R11-1）。
 */
@Component
public class CorrectionInputValidator {

    public ValidCorrection validate(CorrectionRequest request) {
        String staffName = strip(request.staffName());
        String reason = strip(request.correctionReason());

        List<FieldError> errors = new ArrayList<>();
        checkStaffName(staffName, errors);
        checkReason(reason, errors);
        Optional<Integer> version = checkVersion(strip(request.version()), errors);
        if (!errors.isEmpty()) {
            throw new InputValidationException(errors);
        }

        return new ValidCorrection(staffName, reason, version.get());
    }

    private static void checkReason(String value, List<FieldError> errors) {
        if (value.isEmpty()) {
            errors.add(new FieldError("correctionReason", "差し戻しの理由を入力してください"));
        } else if (length(value) > REASON_MAX_LENGTH) {
            errors.add(new FieldError("correctionReason", "差し戻しの理由は500文字以内で入力してください"));
        }
    }
}
