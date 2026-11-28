package com.billform.cdmanager.ui.bills

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.billform.cdmanager.domain.model.Certificate
import com.billform.cdmanager.domain.port.Clock
import com.billform.cdmanager.domain.usecase.ObserveCertificatesUseCase
import java.time.LocalDate
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

/** 单据页（UC-09）。 */
class BillsViewModel(
    observeCertificates: ObserveCertificatesUseCase,
    clock: Clock,
) : ViewModel() {

    val certificates: StateFlow<List<Certificate>> = observeCertificates()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList(),
        )

    val today: LocalDate = clock.today()
}
