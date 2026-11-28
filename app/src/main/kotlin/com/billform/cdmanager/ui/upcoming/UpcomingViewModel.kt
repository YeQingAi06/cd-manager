package com.billform.cdmanager.ui.upcoming

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.billform.cdmanager.domain.model.Certificate
import com.billform.cdmanager.domain.port.Clock
import com.billform.cdmanager.domain.usecase.ObserveUpcomingUseCase
import java.time.LocalDate
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

/** 临期页（UC-05）。 */
class UpcomingViewModel(
    observeUpcoming: ObserveUpcomingUseCase,
    clock: Clock,
) : ViewModel() {

    val certificates: StateFlow<List<Certificate>> = observeUpcoming()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList(),
        )

    val today: LocalDate = clock.today()
}
