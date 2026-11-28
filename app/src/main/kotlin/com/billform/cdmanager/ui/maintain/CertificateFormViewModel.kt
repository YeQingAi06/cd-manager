package com.billform.cdmanager.ui.maintain

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.billform.cdmanager.domain.model.CertificateInput
import com.billform.cdmanager.domain.model.DomainException
import com.billform.cdmanager.domain.model.ErrorCode
import com.billform.cdmanager.domain.policy.TermCalculator
import com.billform.cdmanager.domain.port.CertificateRepository
import com.billform.cdmanager.domain.usecase.AddCertificateUseCase
import com.billform.cdmanager.domain.usecase.UpdateCertificateUseCase
import java.time.LocalDate
import kotlinx.coroutines.launch

/** 表单错误定位字段（UI-13）。 */
enum class FormField {
    BANK,
    TAIL_NUMBER,
    OWNER_CODE,
    TERM_YEARS,
    MATURITY_DATE,
    GENERAL,
}

private fun ErrorCode.toFormField(): FormField = when (this) {
    ErrorCode.E001 -> FormField.BANK
    ErrorCode.E002 -> FormField.TAIL_NUMBER
    ErrorCode.E003 -> FormField.OWNER_CODE
    ErrorCode.E004 -> FormField.MATURITY_DATE
    ErrorCode.E017 -> FormField.TERM_YEARS
    else -> FormField.GENERAL
}

data class CertificateFormState(
    val isEditing: Boolean = false,
    val loading: Boolean = false,
    val bankName: String = "",
    val tailNumber: String = "",
    val ownerCode: String = "",
    val depositDate: LocalDate? = null,
    /** 存储年限原始输入（可为空），见 UI-19 */
    val termYears: String = "",
    val maturityDate: LocalDate? = null,
    /** 是否自动转存（到期后自动续存）。 */
    val autoRenew: Boolean = false,
    val errorField: FormField? = null,
    val errorMessage: String? = null,
    val saved: Boolean = false,
)

/** 新增 / 修改存单表单（UC-01 / UC-02 / UI-10 / UI-13 / UI-19）。 */
class CertificateFormViewModel(
    private val certificateId: String?,
    private val repository: CertificateRepository,
    private val addCertificate: AddCertificateUseCase,
    private val updateCertificate: UpdateCertificateUseCase,
) : ViewModel() {

    var state: CertificateFormState by mutableStateOf(
        CertificateFormState(isEditing = certificateId != null, loading = certificateId != null)
    )
        private set

    init {
        if (certificateId != null) {
            viewModelScope.launch {
                val existing = repository.findById(certificateId)
                state = if (existing == null) {
                    state.copy(loading = false, errorField = FormField.GENERAL, errorMessage = ErrorCode.E007.message)
                } else {
                    state.copy(
                        loading = false,
                        bankName = existing.bankName,
                        tailNumber = existing.tailNumber,
                        ownerCode = existing.ownerCode,
                        depositDate = existing.depositDate,
                        termYears = existing.termYears?.toString().orEmpty(),
                        maturityDate = existing.maturityDate,
                        autoRenew = existing.autoRenew,
                    )
                }
            }
        }
    }

    fun onBankNameChange(value: String) {
        state = state.copy(bankName = value, errorField = null, errorMessage = null)
    }

    fun onTailNumberChange(value: String) {
        state = state.copy(tailNumber = value.filter { it.isDigit() }.take(4), errorField = null, errorMessage = null)
    }

    fun onOwnerCodeChange(value: String) {
        state = state.copy(ownerCode = value, errorField = null, errorMessage = null)
    }

    fun onAutoRenewChange(value: Boolean) {
        state = state.copy(autoRenew = value, errorField = null, errorMessage = null)
    }

    /** 存入日期变化：若年限已填且合法，则自动重算到期日期（R36）。 */
    fun onDepositDateChange(value: LocalDate) {
        state = state.copy(
            depositDate = value,
            maturityDate = autoMaturity(value, state.termYears) ?: state.maturityDate,
            errorField = null,
            errorMessage = null,
        )
    }

    /** 年限变化：若存入日期已填且年限合法，则自动生成到期日期（R36）。 */
    fun onTermYearsChange(value: String) {
        val filtered = value.filter { it.isDigit() }.take(2)
        val depositDate = state.depositDate
        state = state.copy(
            termYears = filtered,
            maturityDate = if (depositDate != null) {
                autoMaturity(depositDate, filtered) ?: state.maturityDate
            } else {
                state.maturityDate
            },
            errorField = null,
            errorMessage = null,
        )
    }

    /** 手动改到期日期：年限保持不变；年限为空时按 R37 反算填入，便于用户确认。 */
    fun onMaturityDateChange(value: LocalDate) {
        val depositDate = state.depositDate
        val derivedTerm = if (state.termYears.isBlank() && depositDate != null && value.isAfter(depositDate)) {
            TermCalculator.derivedYearsOrNull(depositDate, value)?.toString().orEmpty()
        } else {
            state.termYears
        }
        state = state.copy(
            maturityDate = value,
            termYears = derivedTerm,
            errorField = null,
            errorMessage = null,
        )
    }

    private fun autoMaturity(depositDate: LocalDate, rawTerm: String): LocalDate? {
        val years = rawTerm.toIntOrNull() ?: return null
        if (years !in TermCalculator.MIN_YEARS..TermCalculator.MAX_YEARS) return null
        return TermCalculator.maturityOf(depositDate, years)
    }

    fun submit() {
        val current = state
        viewModelScope.launch {
            try {
                val input = CertificateInput(
                    bankName = current.bankName,
                    tailNumber = current.tailNumber,
                    ownerCode = current.ownerCode,
                    depositDate = current.depositDate,
                    maturityDate = current.maturityDate,
                    termYears = current.termYears,
                    autoRenew = current.autoRenew,
                )
                if (current.isEditing) {
                    updateCertificate(requireNotNull(certificateId), input)
                } else {
                    addCertificate(input)
                }
                state = state.copy(saved = true, errorField = null, errorMessage = null)
            } catch (e: DomainException) {
                state = state.copy(errorField = e.errorCode.toFormField(), errorMessage = e.errorCode.message)
            }
        }
    }
}
