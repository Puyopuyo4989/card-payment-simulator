package com.example.cardpayment.cardapplication.web;

import static com.example.cardpayment.cardapplication.web.OperationInputRules.REASON_MAX_LENGTH;
import static com.example.cardpayment.cardapplication.web.OperationInputRules.checkStaffName;
import static com.example.cardpayment.cardapplication.web.OperationInputRules.checkVersion;
import static com.example.cardpayment.cardapplication.web.OperationInputRules.length;
import static com.example.cardpayment.common.web.InputRules.strip;

import com.example.cardpayment.cardapplication.domain.ApplicationStatus;
import com.example.cardpayment.common.web.InputValidationException;
import com.example.cardpayment.common.web.InputValidationException.FieldError;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Component;

/**
 * 状態の変更の入力を確かめる（data-model.md 4 の表、contracts 4 のメッセージの一覧）。DB は読まない。 誤りは toStatus → staffName →
 * rejectionReason → version の順で返す。toStatus が未入力・値の誤りのときは、 否決の理由が要るかどうかが決まらないので、rejectionReason
 * は確かめない。メッセージに入力の値を入れない（research.md R11-1）。
 */
@Component
public class StatusChangeInputValidator {

    public ValidStatusChange validate(StatusChangeRequest request) {
        String toStatusText = strip(request.toStatus());
        String staffName = strip(request.staffName());
        String reason = strip(request.rejectionReason());
        String versionText = strip(request.version());

        List<FieldError> errors = new ArrayList<>();
        Optional<ApplicationStatus> toStatus = checkToStatus(toStatusText, errors);
        checkStaffName(staffName, errors);
        boolean rejecting = toStatus.isPresent() && toStatus.get() == ApplicationStatus.REJECTED;
        if (rejecting) {
            checkReason(reason, errors);
        }
        Optional<Integer> version = checkVersion(versionText, errors);
        if (!errors.isEmpty()) {
            throw new InputValidationException(errors);
        }

        return new ValidStatusChange(
                toStatus.get(), staffName, rejecting ? reason : null, version.get());
    }

    private static Optional<ApplicationStatus> checkToStatus(
            String value, List<FieldError> errors) {
        if (value.isEmpty()) {
            errors.add(new FieldError("toStatus", "変更後の状態を指定してください"));
            return Optional.empty();
        }
        Optional<ApplicationStatus> status = ApplicationStatus.parse(value);
        if (status.isEmpty()) {
            errors.add(
                    new FieldError(
                            "toStatus",
                            "変更後の状態は APPLIED・UNDER_REVIEW・APPROVED・REJECTED のどれかを指定してください"));
        }
        return status;
    }

    private static void checkReason(String value, List<FieldError> errors) {
        if (value.isEmpty()) {
            errors.add(new FieldError("rejectionReason", "否決の理由を入力してください"));
        } else if (length(value) > REASON_MAX_LENGTH) {
            errors.add(new FieldError("rejectionReason", "否決の理由は500文字以内で入力してください"));
        }
    }
}
