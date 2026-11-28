package com.billform.cdmanager.ui.maintain

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.billform.cdmanager.domain.model.Certificate
import com.billform.cdmanager.domain.port.Clock
import com.billform.cdmanager.domain.usecase.DeleteCertificateUseCase
import com.billform.cdmanager.domain.usecase.ObserveCertificatesUseCase
import java.time.LocalDate
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** 现有存单列表页。 */
class CertificateListViewModel(
    observeCertificates: ObserveCertificatesUseCase,
    private val deleteCertificate: DeleteCertificateUseCase,
    clock: Clock,
) : ViewModel() {

    val certificates: StateFlow<List<Certificate>> = observeCertificates()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList(),
        )

    val today: LocalDate = clock.today()

    /** 待确认删除的存单（UI-09）。 */
    var pendingDelete: Certificate? by mutableStateOf(null)
        private set

    fun requestDelete(certificate: Certificate) {
        pendingDelete = certificate
    }

    fun cancelDelete() {
        pendingDelete = null
    }

    fun confirmDelete() {
        val target = pendingDelete ?: return
        pendingDelete = null
        viewModelScope.launch {
            runCatching { deleteCertificate(target.id) }
        }
    }
}
