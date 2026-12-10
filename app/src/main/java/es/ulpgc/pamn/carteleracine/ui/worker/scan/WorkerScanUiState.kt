package es.ulpgc.pamn.carteleracine.ui.worker.scan

import es.ulpgc.pamn.carteleracine.data.remote.dto.TicketValidation
import es.ulpgc.pamn.carteleracine.data.validation.RejectionReason
import es.ulpgc.pamn.carteleracine.data.validation.ValidationError

/** Estado del permiso de cámara tal como lo ve la pantalla. */
enum class CameraPermission { GRANTED, DENIED_CAN_ASK, DENIED_PERMANENT }

/** Fase del escaneo: se escanea, se valida o se muestra un resultado. */
enum class ScanPhase { SCANNING, VALIDATING, VALID, REJECTED, ERROR }

data class WorkerScanUiState(
    val permission: CameraPermission = CameraPermission.DENIED_CAN_ASK,
    val phase: ScanPhase = ScanPhase.SCANNING,
    val ticket: TicketValidation? = null,
    val rejection: RejectionReason? = null,
    val error: ValidationError? = null,
)
