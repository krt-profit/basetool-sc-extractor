package com.basetool.bpextractor.ui.i18n

import androidx.compose.runtime.staticCompositionLocalOf
import kotlin.math.abs

/** The two UI languages: German is the default, English has full parity (design spec §6). */
enum class Lang { DE, EN }

/** Strings for the one-click "An Basetool senden" flow, grouped under `strings.send`. */
class SendStrings(
    val button: String,
    val consentTitle: String,
    val consentBody: String,
    val consentConfirm: String,
    /** The label field of the consent step: this installation's name in „Verbundene Anwendungen". */
    val labelTitle: String,
    val labelHint: String,
    val labelInvalid: String,
    /** The label offered until the member chooses one; never derived from the computer's name. */
    val defaultLabel: String,
    val authTitle: String,
    val authBody: String,
    val authCodeLabel: String,
    /** The button that copies the device code to the clipboard. */
    val authCopyCode: String,
    /** The same button once the code is on the clipboard. */
    val authCodeCopied: String,
    val authOpenBrowser: String,
    /**
     * Shown on the one-time re-login after a stored login with an exportable DPoP key
     * (`CredentialRecord.LegacyExportedKey`) was discarded, explaining why the member signs in again.
     */
    val authKeyUpgrade: String,
    /**
     * Shown when the stored login lacks the scopes this call needs — the one re-login after the move to
     * the exchange API, or after the direct sync was switched on.
     */
    val authScopeUpgrade: String,
    val waiting: String,
    val inProgress: String,
    val resultTitle: String,
    val resultBody: String,
    val openInBasetool: String,
    val saveLocally: String,
    val error: (String) -> String,
    /**
     * The gateway's `403 CLIENT_NOT_ALLOWED` or `CLIENT_SUSPENDED`: this client software is not approved
     * or is suspended in the registry. Distinct from [error] because a retry is pointless and the user
     * needs to be told what would actually fix it.
     */
    val errorClientNotAllowed: (String) -> String,
    /** `403 CLIENT_VERSION_UNSUPPORTED`: this release is below the minimum version; update. */
    val errorVersionUnsupported: (String) -> String,
    /** `401 INSTALLATION_REVOKED` or `CLIENT_REVOKED`: the member disconnected it in the Basetool. */
    val errorRevoked: (String) -> String,
    /** `403 SCOPE_MISSING`: the capability was not granted to this client or its consent was withheld. */
    val errorScopeMissing: (String) -> String,
    /** No persistent key storage on this machine, so the exchange cannot be used; save the file instead. */
    val errorNoPersistentKey: String,
    /** The sign-in returned a token not bound to the key. */
    val errorTokenNotBound: String,
    /**
     * Error shown when the clock is too far off for a DPoP proof even after correction; takes the
     * measured deviation in seconds (negative when the machine runs fast).
     */
    val errorClockSkew: (Long, String) -> String,
    /** `401 UNAUTHENTICATED` again after one refreshed retry. */
    val errorUnauthenticated: String,
    /** `403 TERMS_NOT_ACCEPTED`: the member has to accept the current terms in the Basetool. */
    val errorTermsNotAccepted: String,
    /** `403 PENDING_APPROVAL`: the member's registration awaits approval. */
    val errorPendingApproval: String,
    /** `403 NO_ROLE`, `ACTING_MEMBER_REFUSED` or `NOT_PERMITTED`: the member may not do this. */
    val errorAccountRefused: String,
    /** `429 RATE_LIMITED` or `DPOP_PROOF_LIMIT`; takes the server's wait in seconds, when it named one. */
    val errorSlowDown: (Long?) -> String,
    /** `429 QUOTA_EXCEEDED`; takes the server's wait in seconds, when it named one. */
    val errorQuota: (Long?) -> String,
    /** A temporary outage (`503`, `502`, `409 IDEMPOTENCY_IN_PROGRESS`); takes the server's wait in seconds. */
    val errorUnavailable: (Long?) -> String,
    /** The request did not match the contract (`400`, `413`, `422`); takes the server's detail. */
    val errorRejected: (String) -> String,
    /** More blueprints than one draft may carry; takes their number. Nothing was sent. */
    val errorTooManyItems: (Int) -> String,
    /** The request's reference line under an error; takes the `X-Correlation-Id`. */
    val errorReference: (String) -> String,
    /** Nothing was sent because the back-off after a failure still runs; takes the seconds left. */
    val errorBackOff: (Long) -> String,
    /** The Basetool's sign-in does not offer the exchange yet; nothing was sent. */
    val errorLoginNotReady: String,
)

/** Strings for the opt-in direct blueprint sync, grouped under `strings.sync`. */
class SyncStrings(
    val button: String,
    val consentTitle: String,
    val consentBody: String,
    val consentConfirm: String,
    val workingTitle: String,
    val checkingAccount: String,
    val syncing: String,
    val mismatchTitle: String,
    /** The account check found that the log's account is not the member's; takes the handle. */
    val mismatchBody: (String) -> String,
    val mismatchContinue: String,
    val unconfirmedTitle: String,
    /** The member's profile names no RSI handle, so the check cannot tell; takes the log's handle. */
    val unconfirmedBody: (String) -> String,
    val unconfirmedContinue: String,
    val resultTitle: String,
    /** Takes the products added and the products already owned. */
    val resultAdded: (Int, Int) -> String,
    val resultNothing: String,
    val resultRemovedElsewhere: (Int) -> String,
    val overrideButton: String,
    val resultUnmatched: (Int) -> String,
    val resultAmbiguous: (Int) -> String,
    val resultRefused: (Int) -> String,
)

/** Strings for the "remember me" account surface, grouped under `strings.account`. */
class AccountStrings(
    val connected: String,
    val disconnected: String,
    val disconnect: String,
    val disconnectTitle: String,
    val disconnectBody: String,
    val disconnectConfirm: String,
)

/**
 * Every user-facing UI string of the app, one property or formatter per string, German by default
 * with full English parity ([StringsDe], [StringsEn]). Parameterised messages are lambdas.
 *
 * An interface rather than a class, because a constructor with more than 254 parameters fails at
 * class-load time. To add a string, declare it here and override it in both [StringsDe] and
 * [StringsEn]; function-typed overrides need an explicit type.
 */
interface Strings {
    val tabStart: String
    val tabBlueprints: String
    val tabRefinery: String
    val bpStepOverline: (Int) -> String
    val rfStepOverline: (Int) -> String
    val cancel: String
    val close: String
    val footerManual: String

    val startTitle: String
    val startSubtitle: String
    val startChooseWorkflow: String
    val startLocalNote: String
    val startOpen: String
    val bpCardTitle: String
    val bpCardDesc: String
    val bpCardInputHint: String
    val bpCardBullets: List<String>
    val rfCardTitle: String
    val rfCardDesc: String
    val rfCardInputHint: String
    val rfCardBullets: List<String>
    val unofficialChip: String

    val updTitle: String
    val updBody: (String, String) -> String
    val updSize: (String) -> String
    val updInstall: String
    val updLater: String
    val updDownloading: String
    val updInstalling: String
    val updFailed: (String) -> String
    val updRetry: String

    val bpSteps: List<String>
    val bpAgain: String
    val bpCtaExport: String
    val bpConfigSubtitle: String
    val bpRunningTitle: String
    val bpSummaryTitle: String
    val bpFootReadOnly: String
    val bpFootAnchored: String
    val bpCtxTitle: String
    val bpCtxItems: List<String>
    val bpCtxLastRun: String
    val bpCtxNoRun: String
    val bpSumSuccessTitle: String
    val bpSumSuccessDetail: (Int, Int) -> String
    val bpSumRetentionNote: String
    val bpSumZeroTitle: String
    val bpSumZeroBody: String
    val bpSumZeroLanguage: (String) -> String
    val bpSumZeroLabelMissing: (String) -> String
    val bpLabelChannelFolder: String
    val bpPlaceholderChannel: String
    val bpLabelOutputJson: String
    val bpPlaceholderOutput: String
    val browse: String
    val bpPickerChannelTitle: String
    val bpPickerChannelConfirm: String
    val bpPickerSaveTitle: String
    val bpPickerSaveConfirm: String
    val bpCta: String
    val bpHintReadsLogs: String
    val bpHintFolderMissing: String
    val bpHintWrongFolder: String
    val bpHintValidFolder: (String) -> String
    val bpHintArchiveFolder: (Int) -> String
    val bpSiblingChannelNote: (String) -> String
    val bpHintChannelSuggestion: (String) -> String
    val bpErrSelectChannel: String
    val bpErrFolderNotFound: (String) -> String
    val bpErrSelectOutput: String
    val bpErrOutputIsFolder: String
    val bpErrOutputParentNotWritable: String
    val bpErrOutputFileReadOnly: String
    val bpStatusFixFields: String
    val bpStatusSearching: String
    val bpStatusEvaluating: String
    val bpStatusProcessing: (Int, Int, String) -> String
    val bpStatusNoLogs: String
    val bpStatusAllSkipped: (Int) -> String
    val bpSkippedNote: (Int, String) -> String
    val bpToastNoLogsTitle: String
    val bpToastNoLogsBody: String
    val bpStatusDone: (Int, Int, String) -> String
    val bpToastDoneTitle: String
    val bpToastDoneBody: (Int) -> String
    val bpStatusError: (String) -> String
    val bpToastErrorTitle: String
    val settingsError: String
    val settingsRead: String
    val settingsCorrupt: String
    val settingsWrite: String
    val localGateway: (String) -> String
    val unknownError: String
    val bpShowInFolder: String
    val bpOpenJson: String
    val cannotOpen: (String, String) -> String
    val bpSummaryPlayers: String
    val bpSummaryNoPlayer: String
    val bpAccountUnknown: String
    val bpAccountDetail: (Int, Int) -> String
    val bpAccountHint: String
    val bpSummaryByCategory: String
    val bpSummaryRecent: String

    val rfSteps: List<String>
    val back: String

    val rfPreflightTitle: String
    val rfPreflightSubtitle: String
    val rfOcrTitle: String
    val rfOcrHint: String
    val rfOcrPrimary: String
    val rfOllamaCardTitle: String
    val rfLocalOnly: String
    val rfEndpointLabel: String
    val rfModelLabel: String
    val rfChecking: String
    val rfOllamaReady: String
    val rfOllamaModelMissing: (String) -> String
    val rfPullCta: String
    val rfPullProgress: (String) -> String
    val rfPullFailed: (String) -> String
    val rfVerifyLabel: String
    val rfVerifyOff: String
    val rfVerifyOffer: (String, String) -> String
    val rfVerifyPullCta: String
    val rfModelUnneeded: (String, String) -> String
    val rfModelUpdate: (String, String) -> String
    val rfUpdateCta: String
    val mupTitle: String
    val mupBody: (String, String) -> String
    val rfRemoveCta: String
    val rfRemoveConfirm: (String) -> String
    val rfRemoveConfirmCta: String
    val rfRemoving: (String) -> String
    val rfRemoveFailed: (String, String) -> String
    val rfOllamaUnreachable: String
    val rfInstallHint1: String
    val rfInstallHint2: String
    val rfRetry: String
    val rfHardwareCardTitle: String
    val rfGpuRow: String
    val rfVramRow: String
    val rfRamRow: String
    val rfUnknown: String
    val rfAutoModelChip: (String) -> String
    val rfTierCpu: String
    val rfTierMin: String
    val rfTierRecommended: String
    val rfTierAboveRecommended: String
    val rfTierMinimumInfo: String
    val rfTierBelowMinimum: String
    val rfFallbackLowVram: (String) -> String
    val rfFallbackCpu: (Int) -> String
    val rfScRunningWarning: String
    val rfScAcknowledge: String
    val rfScNotRunning: String
    val rfThrottleNote: String
    val rfEtaPerImage: (Int) -> String
    val rfCtaToImages: String

    val help: String
    val helpTitle: String
    val helpSubtitle: String
    val helpSec1Title: String
    val helpSec1Body: String
    val helpSec2Title: String
    val helpSec2Body: String
    val helpTierRows: List<List<String>>
    val helpSec3Title: String
    val helpStep1Title: String
    val helpStep1Body: String
    val helpStep2Title: String
    val helpStep2Body: String
    val helpStep3Title: String
    val helpStep3Body: String
    val helpInfoTitle: String
    val helpInfoBody: String
    val helpSec4Title: String
    val helpTips: List<List<String>>
    val helpMore: String
    val helpGotIt: String

    val rfImagesTitle: String
    val rfImagesSubtitle: String
    val rfFolderLabel: String
    val rfPickFolder: String
    val rfPickerImagesTitle: String
    val rfPickerImagesConfirm: String
    val rfNoImagesInFolder: String
    val rfStatImages: String
    val rfStatSelected: String
    val rfStatOrder: String
    val rfStatResolution: String
    val rfStatModel: String
    val rfSelectAll: String
    val rfDeselectAll: String
    val rfCropTagAuto: String
    val rfCropTagPre: String
    val rfPasteDropHint: String
    val rfWatchClipboard: String
    val rfRemoveImage: String
    val rfCaptureAberrationTitle: String
    val rfCaptureAberrationHint: String
    val rfCaptureFramingTitle: String
    val rfCaptureFramingHint: String
    val rfLowResNote: (Int) -> String
    val rfTempNote: String
    val rfCtaStartExtraction: String

    val rfExtractTitle: String
    val rfImageOf: (Int, Int) -> String
    val rfConsoleTitle: String
    val rfCancel: String
    val rfCancelled: String
    val rfUnquotedWarning: String
    val rfAllUnquotedNotice: String
    val rfExtractionFailed: (String) -> String
    val rfEtaRemaining: (Int) -> String
    val rfCtaToReview: String
    val rfCtaToExport: String

    val rfReviewTitle: String
    val rfReviewSubtitle: String
    val rfBadgeLayout: (Int) -> String
    val rfFlaggedWarnings: (Int) -> String
    val rfNoFlags: String
    val rfHdrLocation: String
    val rfHdrMethod: String
    val rfHdrCost: String
    val rfHdrDuration: String
    val rfMissingValue: String
    val rfColMaterial: String
    val rfColQuality: String
    val rfColInput: String
    val rfColYield: String
    val rfColRefine: String
    val rfColConfidence: String
    val rfWarningLabel: (String) -> String
    val rfManualNote: String
    val rfRecaptureHint: String
    val rfEditRow: String
    val rfEditApply: String
    val rfEditCancel: String
    val rfEditRevert: String
    val rfEditedTag: String
    val rfUnsavedTitle: String
    val rfUnsavedBody: String
    val rfUnsavedDiscard: String
    val rfUnsavedBack: String
    val rfWarningResolved: String
    val rfAllWarningsResolved: String
    val rfCtaExport: String
    val rfPickerExportTitle: String
    val rfPickerExportConfirm: String
    val rfExportFailed: (String) -> String

    val rfExportTitle: String
    val rfExportSuccess: (String) -> String
    /** Blocks the send when rows carry no quantity (the basetool ingest edge rejects a null qty). */
    val rfSendBlockedMissingQty: (Int) -> String
    /** Blocks the send when an order has no goods rows (`goods` is @NotEmpty at the ingest edge). */
    val rfSendBlockedNoGoods: String
    /** Blocks the send when an order has no source images (`sourceImages` is @NotEmpty there too). */
    val rfSendBlockedNoSourceImages: String
    val rfUploadCardTitle: String
    val rfUploadSteps: List<String>
    val rfProvenanceTitle: String
    val rfProvTool: String
    val rfProvVersion: String
    val rfProvModel: String
    val rfProvSchema: String
    val rfProvPanel: String
    val rfProvGenerated: String
    val rfNewExtraction: String

    val pickerComputer: String
    val pickerParentFolder: String
    val pickerFilter: String
    val pickerNewFolder: String
    val pickerCreate: String
    val pickerQuickAccess: String
    val pickerDrives: String
    val pickerHome: String
    val pickerDocuments: String
    val pickerDesktop: String
    val pickerDownloads: String
    val pickerColName: String
    val pickerColSize: String
    val pickerColModified: String
    val pickerFolderType: String
    val pickerEmpty: String
    val pickerNoMatch: String
    val pickerDenied: String
    val pickerLoading: String
    val pickerShowing: (String) -> String
    val pickerSelected: String
    val pickerFileName: String
    val pickerOverwrite: String
    val pickerInvalidName: String
    val pickerCreateFailed: String
    val pickerPathPlaceholder: String
    val pickerPathNotFound: String
    val pickerClearPath: String
    val send: SendStrings
    val sync: SyncStrings
    val account: AccountStrings
}

/** German catalogue — the default language. */
object StringsDe : Strings {
    override val tabStart = "Start"
    override val tabBlueprints = "Blueprints"
    override val tabRefinery = "Refinery"
    override val bpStepOverline: (Int) -> String = { n -> "Blueprints · Schritt $n / 3" }
    override val rfStepOverline: (Int) -> String = { n -> "Refinery · Schritt $n / 5" }
    override val cancel = "Abbrechen"
    override val close = "Schließen"
    override val footerManual = "Handbuch"

    override val startTitle = "Basetool SC Extractor"
    override val startSubtitle = "Liest Star-Citizen-Daten lokal aus und erzeugt JSON-Dateien für das Basetool — gesendet wird nur, wenn du es auslöst."
    override val startChooseWorkflow = "Workflow wählen"
    override val startLocalNote = "Beide Workflows laufen lokal; Daten verlassen den Rechner nur, wenn du sie ans Basetool sendest."
    override val startOpen = "Öffnen →"
    override val bpCardTitle = "Blueprints"
    override val bpCardDesc = "Liest die erhaltenen Blueprints aus den Game.log-Dateien aus und schreibt sie als JSON."
    override val bpCardInputHint = "Game.log"
    override val bpCardBullets = listOf(
        "Eingabe: Game.log + logbackups",
        "Ausgabe: blueprints.json",
        "Nur Lesezugriff · keine KI nötig",
    )
    override val rfCardTitle = "Refinery"
    override val rfCardDesc = "Liest SETUP-Screenshots per OCR und erzeugt eine RefineryExtract-JSON."
    override val rfCardInputHint = "Screenshots · OCR"
    override val rfCardBullets = listOf(
        "Eingabe: Screenshots (ein Ordner = ein Auftrag)",
        "Ausgabe: RefineryExtract.json",
        "Lokale OCR · optionale Prüfung über Ollama",
    )
    override val unofficialChip = "Inoffizielles Fan-Tool"

    override val updTitle = "Update verfügbar"
    override val updBody: (String, String) -> String = { new, current -> "Version $new ist auf GitHub veröffentlicht — installiert ist v$current." }
    override val updSize: (String) -> String = { mb -> "≈ $mb MB" }
    override val updInstall = "Herunterladen & installieren"
    override val updLater = "Später"
    override val updDownloading = "Update wird heruntergeladen…"
    override val updInstalling = "Installer gestartet — die App wird jetzt beendet und startet nach dem Update automatisch neu. Die Update-Datei wird danach automatisch gelöscht."
    override val updFailed: (String) -> String = { msg -> "Update fehlgeschlagen: $msg" }
    override val updRetry = "Erneut versuchen"

    override val bpSteps = listOf("Konfiguration", "Extraktion", "Zusammenf.")
    override val bpAgain = "Erneut"
    override val bpCtaExport = "Als JSON exportieren"
    override val bpConfigSubtitle = "Quelle und Ziel wählen, dann extrahieren."
    override val bpRunningTitle = "Extraktion läuft"
    override val bpSummaryTitle = "Zusammenfassung"
    override val bpFootReadOnly = "Nur Lesezugriff · gesendet wird nur auf deinen Knopfdruck."
    override val bpFootAnchored = "Verankert auf „Added notification\" — jedes Blueprint wird genau einmal gezählt."
    override val bpCtxTitle = "Was gelesen wird"
    override val bpCtxItems = listOf(
        "Game.log im Channel-Ordner",
        "Alle logbackups\\*.log (plus HOTFIX-Ordner daneben)",
        "Oder ein Archivordner mit losen *.log-Dateien",
        "Nur Blueprint-Notifications — sonst nichts",
    )
    override val bpCtxLastRun = "Letzter Lauf"
    override val bpCtxNoRun = "Noch kein Lauf in dieser Sitzung."
    override val bpSumSuccessTitle = "Export erfolgreich geschrieben"
    override val bpSumSuccessDetail: (Int, Int) -> String = { count, files -> "$count Blueprint(s) · $files Log(s) gescannt" }
    override val bpSumRetentionNote =
        "Gelesen wurde, was noch auf der Platte liegt: Star Citizen räumt alte Logs weg. " +
            "Wer regelmäßig extrahiert, verliert nichts — ältere Sitzungen sind nicht mehr nachholbar."
    override val bpSumZeroTitle = "Keine Blueprints in den gelesenen Logs"
    override val bpSumZeroBody =
        "Das ist der Normalfall, wenn in diesen Sitzungen keine Blueprints erhalten wurden — " +
            "und Star Citizen räumt alte Logs irgendwann weg. Falls du sicher welche erhalten hast: " +
            "Die Meldung im Log ist übersetzt; die Sprachdatei deiner Installation wird dafür " +
            "mitgelesen. Meld dich mit einer Beispielzeile, wenn es trotzdem leer bleibt."
    override val bpSumZeroLanguage: (String) -> String = { lang -> "Spielsprache laut user.cfg: $lang" }
    override val bpSumZeroLabelMissing: (String) -> String = { lang ->
        "Die Sprachdatei „$lang\" enthält keinen Blueprint-Text — Meldungen in dieser Sprache " +
            "kann das Tool nicht erkennen. Aktualisiere das Sprachpaket oder stell die Spielsprache um."
    }
    override val bpLabelChannelFolder = "Star-Citizen-Channel-Ordner"
    override val bpPlaceholderChannel = "z. B. C:\\Program Files\\Roberts Space Industries\\StarCitizen\\LIVE"
    override val bpLabelOutputJson = "Ausgabe-JSON (Ziel)"
    override val bpPlaceholderOutput = "z. B. …\\Dokumente\\blueprints.json"
    override val browse = "Durchsuchen…"
    override val bpPickerChannelTitle = "Channel-Ordner wählen"
    override val bpPickerChannelConfirm = "Diesen Ordner wählen"
    override val bpPickerSaveTitle = "JSON-Ausgabedatei wählen"
    override val bpPickerSaveConfirm = "Speichern"
    override val bpCta = "Blueprints extrahieren"
    override val bpHintReadsLogs =
        "Liest die Game.log in diesem Ordner und alle Logs im Unterordner „logbackups\" — " +
            "oder lose *.log-Dateien, wenn du einen Archivordner wählst."
    override val bpHintFolderMissing = "Ordner existiert nicht."
    override val bpHintWrongFolder = "Ordner gefunden, aber weder Game.log/logbackups noch *.log-Dateien darin."
    override val bpHintValidFolder: (String) -> String = { found -> "Gültiger Channel-Ordner ($found erkannt)." }
    override val bpHintArchiveFolder: (Int) -> String = { count ->
        "Archivordner mit $count losen Log-Datei(en) — wird gelesen wie ein „logbackups\"-Ordner."
    }
    override val bpSiblingChannelNote: (String) -> String = { name ->
        "$name-Ordner daneben gefunden — dessen Logs werden zusätzlich ausgelesen."
    }
    override val bpHintChannelSuggestion: (String) -> String = { path -> "Meintest du $path?" }
    override val bpErrSelectChannel = "Bitte einen Channel-Ordner auswählen."
    override val bpErrFolderNotFound: (String) -> String = { path -> "Ordner nicht gefunden: $path" }
    override val bpErrSelectOutput = "Bitte einen Ziel-Pfad für die JSON angeben."
    override val bpErrOutputIsFolder = "Der Ziel-Pfad ist ein Ordner — bitte einen Dateinamen angeben."
    override val bpErrOutputParentNotWritable = "Der Ziel-Ordner kann nicht angelegt oder beschrieben werden."
    override val bpErrOutputFileReadOnly = "Die Ziel-Datei ist schreibgeschützt."
    override val bpStatusFixFields = "Bitte die markierten Felder korrigieren."
    override val bpStatusSearching = "Suche Log-Dateien…"
    override val bpStatusEvaluating = "Werte aus…"
    override val bpStatusProcessing: (Int, Int, String) -> String = { done, total, label -> "Verarbeite Datei $done/$total: $label" }
    override val bpStatusNoLogs = "Keine Game.log, kein „logbackups\"-Ordner und keine losen *.log-Dateien gefunden."
    override val bpStatusAllSkipped: (Int) -> String = { count -> "Keine Log-Datei lesbar — $count Datei(en) übersprungen." }
    override val bpSkippedNote: (Int, String) -> String = { count, names -> "$count Log(s) übersprungen (nicht lesbar): $names" }
    override val bpToastNoLogsTitle = "Keine Logs gefunden"
    override val bpToastNoLogsBody = "Im Channel-Ordner wurde keine Game.log gefunden."
    override val bpStatusDone: (Int, Int, String) -> String = { count, files, path -> "Fertig: $count Blueprint(s) aus $files Datei(en) geschrieben nach $path" }
    override val bpToastDoneTitle = "Fertig"
    override val bpToastDoneBody: (Int) -> String = { count -> "$count Blueprint(s) gespeichert." }
    override val bpStatusError: (String) -> String = { msg -> "Fehler: $msg" }
    override val bpToastErrorTitle = "Fehler"
    override val settingsError = "Einstellungen"
    override val settingsRead = "Die Einstellungen lassen sich nicht lesen. Die App verwendet die Standardwerte."
    override val settingsCorrupt = "Die Einstellungen sind beschädigt. Eine Sicherung liegt neben config.json. Bitte prüfe die Standardwerte und die Synchronisierung."
    override val settingsWrite = "Die Einstellungen konnten nicht gespeichert werden. Prüfe den freien Speicherplatz und die Schreibrechte."
    override val localGateway: (String) -> String = { "Lokales Ziel für Senden und Synchronisieren: $it" }
    override val unknownError = "Unbekannter Fehler"
    override val bpShowInFolder = "Im Ordner anzeigen"
    override val bpOpenJson = "JSON öffnen"
    override val cannotOpen: (String, String) -> String = { name, msg -> "Konnte „$name\" nicht öffnen: $msg" }
    override val bpSummaryPlayers = "Spielkonto:"
    override val bpSummaryNoPlayer = "(keiner erkannt)"
    override val bpAccountUnknown = "(ohne Anmeldezeile)"
    override val bpAccountDetail: (Int, Int) -> String = { files, count -> "$files Log(s) · $count" }
    override val bpAccountHint =
        "Die Logs stammen von mehreren Spielkonten. Gespeichert und gesendet werden nur die " +
            "Blueprints des gewählten Kontos."
    override val bpSummaryByCategory = "Blueprints nach Kategorie:"
    override val bpSummaryRecent = "Letzte erhaltene Blueprints:"

    override val rfSteps = listOf("Vorprüfung", "Bilder", "Extraktion", "Review", "Export")
    override val back = "Zurück"
    override val rfRemoveImage = "Bild entfernen"

    override val rfPreflightTitle = "Vorprüfung & Setup"
    override val rfPreflightSubtitle = "Die integrierte Texterkennung läuft lokal und braucht weder Ollama noch eine separate GPU."
    override val rfOcrTitle = "PP-OCRv6 Small · optionale KI-Prüfung"
    override val rfOcrHint = "Bei unklaren Zeilen kann die App den Bildausschnitt an Ollama auf diesem PC senden. Sind beide Modelle aktiv, prüft das zweite nur offene Fälle."
    override val rfOcrPrimary = "Qwen3-VL (8B oder 4B je nach Hardware)"
    override val rfOllamaCardTitle = "Ollama-Laufzeit"
    override val rfLocalOnly = "Nur lokale Adressen sind erlaubt. Beispiel: http://localhost:11434"
    override val rfEndpointLabel = "Endpoint"
    override val rfModelLabel = "Modell"
    override val rfChecking = "Prüfe…"
    override val rfOllamaReady = "Erreichbar · Modell vorhanden · bereit."
    override val rfOllamaModelMissing: (String) -> String = { model -> "Modell „$model\" ist nicht installiert." }
    override val rfPullCta = "Laden"
    override val rfPullProgress: (String) -> String = { status -> "Lade Modell… $status" }
    override val rfPullFailed: (String) -> String = { msg -> "Modell-Download fehlgeschlagen: $msg" }
    override val rfVerifyLabel = "Zweitprüfung"
    override val rfVerifyOff = "aus"
    override val rfVerifyOffer: (String, String) -> String = { model, size ->
        "„$model\" ($size) prüft verbleibende Unklarheiten. Lade es herunter oder deaktiviere die Zweitprüfung."
    }
    override val rfVerifyPullCta = "Zweitprüfung laden"
    override val rfModelUnneeded: (String, String) -> String = { model, size ->
        "„$model\" ($size) braucht der Extractor auf diesem PC nicht mehr."
    }
    override val rfModelUpdate: (String, String) -> String = { model, size ->
        "Neue Version von „$model\" verfügbar ($size)."
    }
    override val rfUpdateCta = "Aktualisieren"
    override val mupTitle = "KI-Modell-Update verfügbar"
    override val mupBody: (String, String) -> String = { model, size ->
        "Für die Refinery-Erkennung gibt es eine neue Version von „$model\" ($size). Ollama lädt sie lokal herunter."
    }
    override val rfRemoveCta = "Entfernen"
    override val rfRemoveConfirm: (String) -> String = { model ->
        "„$model\" aus Ollama löschen? Andere Programme, die es nutzen, müssen es dann neu laden."
    }
    override val rfRemoveConfirmCta = "Löschen"
    override val rfRemoving: (String) -> String = { model -> "Entferne „$model\"…" }
    override val rfRemoveFailed: (String, String) -> String = { model, msg -> "„$model\" ließ sich nicht entfernen: $msg" }
    override val rfOllamaUnreachable = "Ollama ist nicht erreichbar."
    override val rfInstallHint1 = "1. Ollama von ollama.com herunterladen und installieren."
    override val rfInstallHint2 = "2. „ollama serve\" starten (Standard-Port 11434), dann erneut prüfen."
    override val rfRetry = "Erneut prüfen"
    override val rfHardwareCardTitle = "Hardware-Vorprüfung"
    override val rfGpuRow = "GPU"
    override val rfVramRow = "VRAM"
    override val rfRamRow = "RAM"
    override val rfUnknown = "unbekannt"
    override val rfAutoModelChip: (String) -> String = { model -> "Auto-Auswahl: $model" }
    override val rfTierCpu = "CPU"
    override val rfTierMin = "MIN 8 GB"
    override val rfTierRecommended = "EMPF 12 GB+"
    override val rfTierAboveRecommended = "Empfohlene GPU-Stufe erreicht."
    override val rfTierMinimumInfo = "8-GB-Stufe · für Qwen3-VL wird die kompakte Variante empfohlen."
    override val rfTierBelowMinimum = "Unter der Mindeststufe — Fallback wählen:"
    override val rfFallbackLowVram: (String) -> String = { model -> "Low-VRAM-Modell ($model)" }
    override val rfFallbackCpu: (Int) -> String = { eta -> "CPU-Modus — funktioniert, aber langsam (≈ ${eta}s pro Bild)" }
    override val rfScRunningWarning = "Star Citizen läuft — VLM und Spiel teilen sich GPU/VRAM. Für eine sichere Extraktion SC schließen."
    override val rfScAcknowledge = "Trotzdem fortfahren"
    override val rfScNotRunning = "Star Citizen läuft nicht — GPU frei."
    override val rfThrottleNote = "Drosselung aktiv · ein Bild nach dem anderen."
    override val rfEtaPerImage: (Int) -> String = { s -> "≈ ${s}s pro Bild" }
    override val rfCtaToImages = "Weiter: Bilder laden"

    override val help = "Hilfe"
    override val helpTitle = "Hilfe — Voraussetzungen & Installation"
    override val helpSubtitle = "Was die Bilderkennung braucht und wie du die Software einrichtest."
    override val helpSec1Title = "So funktioniert die Bilderkennung"
    override val helpSec1Body = "Die integrierte OCR erkennt Texte und Zahlen mit lokalen neuronalen Netzen. Schalter werden im Bild ausgewertet. Für die zusätzliche Prüfung unsicherer Zeilen kannst du ein oder zwei Sprachmodelle aktivieren."
    override val helpSec2Title = "Hardware für die optionale KI-Prüfung"
    override val helpSec2Body = "Für Qwen3-VL wählt die App die Modellgröße anhand des Grafikspeichers. Qwen3.5 benötigt auch als einziges Zusatzmodell ausreichend Speicher."
    override val helpTierRows = listOf(
        listOf("Empfohlen", "≥ 12 GB VRAM", "qwen3-vl:8b", "≈ 4–5 s / Bild"),
        listOf("Minimum", "≥ 8 GB VRAM", "qwen3-vl:4b", "≈ 4 s / Bild"),
        listOf("Darunter", "CPU-Modus", "qwen3-vl:4b", "≈ 30 s / Bild (langsam)"),
    )
    override val helpSec3Title = "Optional · Ollama installieren"
    override val helpStep1Title = "Ollama herunterladen & installieren"
    override val helpStep1Body = "Lade Ollama von der offiziellen Seite und installiere es."
    override val helpStep2Title = "Ollama-Dienst starten"
    override val helpStep2Body = "Startet den lokalen Dienst auf Port 11434 (läuft nach der Installation meist automatisch)."
    override val helpStep3Title = "Vision-Modell laden"
    override val helpStep3Body = "Lädt das Modell einmalig herunter (~6 GB). Oder einfach die App machen lassen — die Vorprüfung erkennt ein fehlendes Modell und lädt es auf Klick mit Fortschrittsanzeige."
    override val helpInfoTitle = "Kein separates Java/Python nötig"
    override val helpInfoBody = "Die App enthält die OCR und ihre Laufzeit. Nur die optionale Prüfung benötigt Ollama."
    override val helpSec4Title = "Tipps für gute Ergebnisse"
    override val helpTips = listOf(
        listOf("Star Citizen vorher schließen", "VLM und Spiel teilen sich GPU/VRAM — bei laufendem SC drohen Ruckler und langsame Extraktion."),
        listOf("Erst „GET QUOTE\", dann Screenshot", "Vor der Quote zeigt das Panel keine Ausbeute, Kosten und Dauer — solche Aufnahmen werden als unvollständig markiert."),
        listOf("1 Ordner = 1 Auftrag", "Alle Screenshots eines Auftrags (auch gescrollte Teilbilder) in einen Ordner legen — die App fügt sie zusammen."),
        listOf("Auflösung 1080p bis 8K", "Auch Ultrawide; alternativ ein bereits manuell zugeschnittenes Panel-Bild (wird als „vorgecroppt\" erkannt)."),
    )
    override val helpMore = "Mehr unter ollama.com"
    override val helpGotIt = "Verstanden"

    override val rfImagesTitle = "Bilder laden"
    override val rfImagesSubtitle = "1 Ordner = 1 Auftrag — alle Screenshots desselben Auftrags in einen Ordner legen. Vor dem Aufnehmen im Spiel GET QUOTE drücken."
    override val rfFolderLabel = "Screenshot-Ordner"
    override val rfPickFolder = "Ordner wählen"
    override val rfPickerImagesTitle = "Screenshot-Ordner wählen"
    override val rfPickerImagesConfirm = "Diesen Ordner wählen"
    override val rfNoImagesInFolder = "Keine PNG/JPG-Bilder in diesem Ordner gefunden."
    override val rfStatImages = "Bilder"
    override val rfStatSelected = "Ausgewählt"
    override val rfStatOrder = "Auftrag"
    override val rfStatResolution = "Auflösung"
    override val rfStatModel = "Modell"
    override val rfSelectAll = "Alle auswählen"
    override val rfDeselectAll = "Alle abwählen"
    override val rfCropTagAuto = "vlm"
    override val rfCropTagPre = "vorgecroppt"
    override val rfPasteDropHint = "Strg+V fügt ein Bild aus der Zwischenablage ein (z. B. Snipping Tool) — Bilder lassen sich auch per Drag & Drop hierher ziehen."
    override val rfWatchClipboard =
        "Zwischenablage beobachten — jedes neue Bild (z. B. per Druck-Taste im Spiel) wird automatisch übernommen, ohne ins Tool zu wechseln"
    override val rfCaptureAberrationTitle = "Chromatische Aberration vor der Aufnahme ausschalten"
    override val rfCaptureAberrationHint = "Den Regler in den Star-Citizen-Grafikeinstellungen auf 0 stellen, bevor die Screenshots entstehen — die Farbsäume machen Ziffern für das Modell mehrdeutig und sind nachträglich nicht entfernbar."
    override val rfCaptureFramingTitle = "Frontal und in höchster Auflösung aufnehmen"
    override val rfCaptureFramingHint = "Gerade auf den Bildschirm blicken (nicht schräg/seitlich) und in der höchstmöglichen Monitorauflösung aufnehmen — verzerrte oder niedrig aufgelöste Ziffern liest das Modell unzuverlässig. 4K ist nicht nötig, aber je höher die Auflösung, desto sicherer."
    override val rfLowResNote: (Int) -> String = { n -> "$n Bild(er) niedrig aufgelöst (kein Vollbild) — für sichere Ziffern als Vollbild in höchster Auflösung erneut aufnehmen." }
    override val rfTempNote = "Eingefügte Bilder ohne gewählten Ordner liegen in einem temporären Ordner und werden beim Beenden gelöscht."
    override val rfCtaStartExtraction = "Extraktion starten"

    override val rfExtractTitle = "Extraktion"
    override val rfImageOf: (Int, Int) -> String = { done, total -> "Bild $done / $total" }
    override val rfConsoleTitle = "Konsole"
    override val rfCancel = "Abbrechen"
    override val rfCancelled = "Extraktion abgebrochen."
    override val rfUnquotedWarning = "Screenshot vor GET QUOTE aufgenommen — Ausbeute/Kosten fehlen. Im Spiel GET QUOTE drücken und erneut aufnehmen."
    override val rfAllUnquotedNotice = "Alle Bilder sind im GET-QUOTE-Zustand — der Export wird im Basetool als Auftrag ohne Quote markiert."
    override val rfExtractionFailed: (String) -> String = { msg -> "Extraktion fehlgeschlagen: $msg" }
    override val rfEtaRemaining: (Int) -> String = { s -> "≈ ${s}s verbleibend" }
    override val rfCtaToReview = "Weiter: Review"
    override val rfCtaToExport = "Weiter zum Export"

    override val rfReviewTitle = "Review & Bestätigung"
    override val rfReviewSubtitle = "Extrahierte Werte prüfen und bei Bedarf korrigieren (✎) — gespeichert wird erst beim Import im Basetool."
    override val rfBadgeLayout: (Int) -> String = { pct -> "Layout $pct %" }
    override val rfFlaggedWarnings: (Int) -> String = { n -> "$n Auffälligkeit(en) — bitte prüfen." }
    override val rfNoFlags = "Keine Auffälligkeiten."
    override val rfHdrLocation = "Standort"
    override val rfHdrMethod = "Methode"
    override val rfHdrCost = "Gesamtkosten"
    override val rfHdrDuration = "Dauer"
    override val rfMissingValue = "fehlt"
    override val rfColMaterial = "Material"
    override val rfColQuality = "Qualität"
    override val rfColInput = "Input"
    override val rfColYield = "Ausbeute"
    override val rfColRefine = "Refine"
    override val rfColConfidence = "Konfidenz"
    override val rfWarningLabel: (String) -> String = { warning ->
        when (warning) {
            "UNQUOTED_ORDER" -> "Auftrag ohne Quote (vor GET QUOTE aufgenommen)"
            "SUM_MISMATCH" -> "Sichtbare Mengen übersteigen den TO-REFINE-Gesamtwert"
            "SCROLL_GAP" -> "Die Materialliste ist unvollständig. Ergänze einen überlappenden Screenshot."
            "IMPLAUSIBLE_CELL" -> "Mindestens eine Zelle ist unplausibel (nicht numerisch)"
            "REFINE_CORRECTED" -> "Refine-Schalter anhand der YIELD-Spalte korrigiert"
            "VERIFY_CORRECTED" -> "Menge oder Ausbeute nach Zweitprüfung korrigiert — bitte prüfen"
            "VERIFY_MISMATCH" -> "Zweitmodell-Abgleich: Modelle widersprechen sich — markierte Zeilen prüfen"
            "CTA_MISMATCH" -> "Button-Beschriftung widerspricht dem Quote-Status — Kopfzeile prüfen"
            "YIELD_RATIO_OUTLIER" -> "Ausbeute/Menge passt nicht zu den anderen Zeilen dieses Materials — Ziffern prüfen"
            "STITCH_CONTESTED" -> "Zeile in mehreren Screenshots unterschiedlich gelesen — Wert prüfen"
            "CHECKSUM_REPAIRED" -> "QTY-Ziffer automatisch über die TO-REFINE-Summe korrigiert — bitte prüfen"
            "YIELD_REPAIRED" -> "Ausbeute-Ziffer automatisch über die Materialrate korrigiert — bitte prüfen"
            "YIELD_OCR_REPAIRED" -> "Ausbeute-Ziffer per OCR-Abgleich (durch die Materialrate bestätigt) korrigiert — bitte prüfen"
            "OCR_REVIEW" -> "Unsichere OCR-Lesung – markierte Zeilen und Vollständigkeit prüfen"
            "OCR_RECHECKED" -> "Wert nach erneuter OCR-Lesung korrigiert — bitte prüfen"
            "DIGIT_CORRECTED" -> "Ziffer anhand der Zeichenform korrigiert — bitte prüfen"
            "OCR_CORRECTED" -> "Qualität per Mehrheit aus Hauptmodell, Zweitprüfung und OCR korrigiert — bitte prüfen"
            "OCR_CONTESTED" -> "Qualität: Modelle/OCR widersprechen sich ohne Mehrheit — markierte Zeile prüfen"
            "QTY_OCR_CONTESTED" -> "Menge einer Refine-OFF-Zeile: OCR liest sie anders als das Modell — markierte Zeile prüfen"
            "TO_REFINE_CONTESTED" -> "TO-REFINE-Gesamtwert (Checksummen-Anker) von OCR/Zweitmodell bestritten — Kopfzeile prüfen"
            "GLYPH_VETOED" -> "Ziffern-Korrektur zurückgehalten: die Ziffernform im Bild zeigt den gelesenen Wert — markierte Zeile prüfen"
            else -> warning
        }
    }
    override val rfManualNote = "Bleibt manuell — bitte im Basetool ergänzen: Besitzer · Mission · Sonstige Kosten · Erzverkäufe · Start."
    override val rfRecaptureHint = "Unsichere Werte? Mit „Zurück\" zu den Bildern, den Auftrag näher/größer und frontal erneut aufnehmen (neue Screenshots werden automatisch eingelesen) und neu extrahieren."
    override val rfEditRow = "Zeile korrigieren"
    override val rfEditApply = "Übernehmen"
    override val rfEditCancel = "Verwerfen"
    override val rfEditRevert = "Gelesenen Wert wiederherstellen"
    override val rfEditedTag = "manuell"
    override val rfUnsavedTitle = "Ungespeicherte Korrektur"
    override val rfUnsavedBody = "Eine Zeile oder ein Feld ist noch in Bearbeitung und wurde nicht mit „Übernehmen“ (✓) bestätigt. " +
        "Wenn du jetzt fortfährst, geht diese Korrektur verloren."
    override val rfUnsavedDiscard = "Verwerfen & weiter"
    override val rfUnsavedBack = "Zurück zum Bearbeiten"
    override val rfWarningResolved = "durch Korrektur behoben"
    override val rfAllWarningsResolved = "Alle Auffälligkeiten durch Korrekturen behoben."
    override val rfCtaExport = "Als JSON exportieren"
    override val rfPickerExportTitle = "RefineryExtract-JSON speichern"
    override val rfPickerExportConfirm = "Speichern"
    override val rfExportFailed: (String) -> String = { msg -> "Export fehlgeschlagen: $msg" }

    override val rfExportTitle = "Export & Upload"
    override val rfExportSuccess: (String) -> String = { path -> "RefineryExtract-JSON geschrieben: $path" }
    override val rfSendBlockedMissingQty: (Int) -> String = { n ->
        "Senden nicht möglich: Bei $n Zeile(n) konnte die Menge nicht gelesen werden. Bitte im Schritt " +
            "„Review“ die betroffenen Zeilen korrigieren (✎) oder die Screenshots in höherer Auflösung neu aufnehmen."
    }
    override val rfSendBlockedNoGoods =
        "Senden nicht möglich: Der Auftrag enthält keine einzige Warenzeile. Das Basetool nimmt nur " +
            "Aufträge mit mindestens einer Zeile an. Bitte einen Screenshot verwenden, der die " +
            "Warenliste vollständig zeigt, und die Extraktion wiederholen."
    override val rfSendBlockedNoSourceImages =
        "Senden nicht möglich: Zum Auftrag ist kein Quell-Screenshot hinterlegt. Das Basetool verlangt " +
            "mindestens einen als Nachweis. Bitte die Extraktion mit den Screenshots erneut starten."
    override val rfUploadCardTitle = "In das Basetool hochladen"
    override val rfUploadSteps = listOf(
        "1. Basetool öffnen → Flotte & Logistik → Raffinerieverwaltung.",
        "2. „Neuer Auftrag“ wählen, dann „Aus Screenshot-Extract importieren (JSON)“.",
        "3. Die exportierte JSON-Datei auswählen.",
        "4. Das vorausgefüllte Formular prüfen, ergänzen und speichern.",
    )
    override val rfProvenanceTitle = "Provenienz"
    override val rfProvTool = "Tool"
    override val rfProvVersion = "Version"
    override val rfProvModel = "Modell"
    override val rfProvSchema = "Schema"
    override val rfProvPanel = "Panel"
    override val rfProvGenerated = "Erstellt"
    override val rfNewExtraction = "Neue Extraktion"

    override val pickerComputer = "Computer"
    override val pickerParentFolder = "Übergeordneter Ordner"
    override val pickerFilter = "Filtern…"
    override val pickerNewFolder = "Neuer Ordner"
    override val pickerCreate = "Anlegen"
    override val pickerQuickAccess = "Schnellzugriff"
    override val pickerDrives = "Laufwerke"
    override val pickerHome = "Home"
    override val pickerDocuments = "Dokumente"
    override val pickerDesktop = "Desktop"
    override val pickerDownloads = "Downloads"
    override val pickerColName = "Name"
    override val pickerColSize = "Größe"
    override val pickerColModified = "Geändert"
    override val pickerFolderType = "Ordner"
    override val pickerEmpty = "Dieser Ordner ist leer."
    override val pickerNoMatch = "Kein Treffer."
    override val pickerDenied = "Kein Zugriff auf diesen Ordner."
    override val pickerLoading = "Lädt…"
    override val pickerShowing: (String) -> String = { pattern -> "Anzeige: $pattern" }
    override val pickerSelected = "Ausgewählt"
    override val pickerFileName = "Dateiname"
    override val pickerOverwrite = "Datei existiert bereits — wird überschrieben."
    override val pickerInvalidName = "Ungültiger Dateiname."
    override val pickerCreateFailed = "Ordner konnte nicht angelegt werden."
    override val pickerPathPlaceholder = "Pfad eingeben oder einfügen…"
    override val pickerPathNotFound = "Pfad existiert nicht oder ist nicht erreichbar."
    override val pickerClearPath = "Pfad leeren"
    override val send =
        SendStrings(
            button = "An Basetool senden",
            consentTitle = "An Basetool senden",
            consentBody =
                "Die erzeugte JSON-Datei wird über eine verschlüsselte Verbindung an dein eigenes " +
                    "Basetool-Konto gesendet (Blueprint-Namen bzw. die abgelesenen Mengen/Beträge — " +
                    "kein Spieler-Handle, keine Ordner- oder Dateinamen). Danach öffnet sich die " +
                    "Basetool-Seite mit vorausgefüllten Werten — gespeichert wird erst nach deiner " +
                    "Prüfung dort. Bilder und Logs verlassen deinen Rechner nie.",
            consentConfirm = "Senden",
            labelTitle = "Name dieser Installation",
            labelHint =
                "Unter diesem Namen erscheint dieser PC im Basetool unter „Verbundene Anwendungen“, " +
                    "wo du ihn auch trennen kannst. Höchstens 40 Zeichen: Buchstaben, Ziffern, " +
                    "Leerzeichen, - _ und .",
            labelInvalid =
                "Bitte 1–40 Zeichen aus Buchstaben, Ziffern, Leerzeichen, - _ und . verwenden " +
                    "(nicht mit einem Leerzeichen beginnen).",
            defaultLabel = "Windows-PC",
            authTitle = "Im Browser bestätigen",
            authBody =
                "Wir haben deinen Browser geöffnet. Melde dich an (falls nötig), gib dort den unten " +
                    "gezeigten Code ein und bestätige die Freigabe. Gib nur Codes ein, die dir diese " +
                    "App gerade anzeigt.",
            authCodeLabel = "Code:",
            authCopyCode = "Code kopieren",
            authCodeCopied = "Kopiert",
            authOpenBrowser = "Browser erneut öffnen",
            authKeyUpgrade =
                "Einmalige Neuanmeldung nach dem Update: Deine gespeicherte Anmeldung wird ab jetzt " +
                    "mit einem Schlüssel geschützt, den Windows nicht herausgibt — eine kopierte " +
                    "Anmeldung ist damit auf keinem anderen Rechner nutzbar. Die bisherige Anmeldung " +
                    "wurde dafür abgemeldet und gelöscht.",
            authScopeUpgrade =
                "Einmalige Neuanmeldung: Der Extractor spricht jetzt die neue Austausch-Schnittstelle " +
                    "des Basetools (oder du hast gerade die direkte Synchronisation eingeschaltet), und " +
                    "dafür braucht deine Anmeldung neue Berechtigungen. Die bisherige Anmeldung wurde " +
                    "abgemeldet und gelöscht.",
            waiting = "Warte auf Freigabe…",
            inProgress = "Sende an Basetool…",
            resultTitle = "Gesendet",
            resultBody =
                "Die Daten liegen in deinem Basetool bereit. Öffne die Seite, um sie zu prüfen " +
                    "und zu speichern.",
            openInBasetool = "Im Basetool öffnen",
            saveLocally = "Stattdessen als JSON speichern",
            error = { msg -> "Versand fehlgeschlagen: $msg" },
            errorClientNotAllowed = { msg ->
                "Versand abgelehnt: Das Basetool nimmt Daten nur von freigegebenen Programmen an, und " +
                    "dieses hier steht nicht auf der Liste. Ein erneuter Versuch ändert daran nichts. " +
                    "Bitte eine offizielle Version des Basetool SC Extractors verwenden (siehe " +
                    "GitHub-Releases) und bei bestehender Freigabe @greluc kontaktieren.\n\nMeldung " +
                    "des Basetools: $msg"
            },
            errorVersionUnsupported = { msg ->
                "Versand abgelehnt: Diese Version des SC Extractors ist zu alt. Bitte auf die neueste " +
                    "Version aktualisieren (Startbildschirm oder GitHub-Releases).\n\nMeldung des " +
                    "Basetools: $msg"
            },
            errorRevoked = { msg ->
                "Versand abgelehnt: Diese Verbindung wurde im Basetool unter „Verbundene Anwendungen“ " +
                    "getrennt. Die gespeicherte Anmeldung wurde gelöscht; beim nächsten Senden meldest " +
                    "du dich neu an.\n\nMeldung des Basetools: $msg"
            },
            errorScopeMissing = { msg ->
                "Versand abgelehnt: Diese Funktion ist für den SC Extractor im Basetool gerade nicht " +
                    "freigegeben, oder du hast sie bei der Anmeldung nicht bestätigt. Bitte später " +
                    "erneut versuchen oder @greluc fragen.\n\nMeldung des Basetools: $msg"
            },
            errorNoPersistentKey =
                "Senden ist auf diesem Rechner nicht möglich: Windows stellt keinen Schlüsselspeicher " +
                    "bereit, in dem der Extractor seinen Anmeldeschlüssel dauerhaft und nicht " +
                    "exportierbar ablegen kann. Speichere die Daten stattdessen als JSON und importiere " +
                    "sie im Basetool.",
            errorTokenNotBound =
                "Versand fehlgeschlagen: Die Anmeldung hat kein an diesen Rechner gebundenes Token " +
                    "geliefert. Bitte später erneut versuchen oder @greluc melden.",
            errorClockSkew = { seconds, msg ->
                val direction = if (seconds < 0) "vor" else "nach"
                "Versand fehlgeschlagen: Deine Systemuhr geht rund ${abs(seconds)} Sekunden " +
                    "$direction. Die Anmeldung wird nur in einem engen Zeitfenster von wenigen " +
                    "Sekunden akzeptiert, deshalb schlägt sie fehl. Bitte unter Einstellungen → " +
                    "Zeit und Sprache → Datum und Uhrzeit die Uhr synchronisieren und es erneut " +
                    "versuchen.\n\nMeldung des Servers: $msg"
            },
            errorUnauthenticated =
                "Versand fehlgeschlagen: Das Basetool hat die Anmeldung auch nach einer Erneuerung nicht " +
                    "angenommen. Bitte später erneut versuchen; hilft das nicht, über „Vom Basetool " +
                    "trennen“ abmelden und beim nächsten Senden neu anmelden.",
            errorTermsNotAccepted =
                "Versand abgelehnt: Du hast die aktuellen Nutzungsbedingungen des Basetools noch nicht " +
                    "angenommen. Bitte das Basetool im Browser öffnen, zustimmen und erneut senden.",
            errorPendingApproval =
                "Versand abgelehnt: Deine Registrierung im Basetool wartet noch auf Freischaltung. " +
                    "Sobald sie freigeschaltet ist, kannst du senden.",
            errorAccountRefused =
                "Versand abgelehnt: Dein Basetool-Konto darf das nicht. Ein erneuter Versuch ändert " +
                    "daran nichts — bitte @greluc oder die Organisationsleitung fragen.",
            errorSlowDown = { seconds ->
                "Das Basetool bittet um eine Pause: Es kamen zu viele Anfragen in kurzer Zeit. Bitte " +
                    (if (seconds != null) "in etwa $seconds Sekunden " else "gleich ") + "erneut versuchen."
            },
            errorQuota = { seconds ->
                "Das Tageskontingent für Übertragungen ist aufgebraucht. Bitte " +
                    (if (seconds != null) "in etwa ${(seconds + 3599) / 3600} Stunde(n) " else "morgen ") +
                    "erneut versuchen."
            },
            errorUnavailable = { seconds ->
                "Das Basetool ist gerade nicht erreichbar. Bitte " +
                    (if (seconds != null) "in etwa $seconds Sekunden " else "gleich ") + "erneut versuchen."
            },
            errorRejected = { msg ->
                "Versand abgelehnt: Die Daten passen nicht zum Format des Basetools. Bitte die Datei " +
                    "stattdessen als JSON speichern und @greluc melden.\n\nMeldung des Basetools: $msg"
            },
            errorTooManyItems = { n ->
                "Nicht gesendet: $n Blueprints sind mehr, als ein Import aufnehmen kann (höchstens " +
                    "2000). Bitte stattdessen „Blueprints synchronisieren“ verwenden."
            },
            errorReference = { ref -> "Referenz für eine Meldung: $ref" },
            errorBackOff = { seconds ->
                "Noch nicht gesendet: Nach einem Fehler wartet der Extractor, bevor er es erneut " +
                    "versucht. Bitte in etwa $seconds Sekunden noch einmal."
            },
            errorLoginNotReady =
                "Noch nicht möglich: Die Anmeldung für diese Version ist im Basetool noch nicht " +
                    "freigeschaltet. Das ist während der Umstellung auf die neue Schnittstelle kurz so. " +
                    "Bitte später erneut versuchen — so lange kannst du die Daten als JSON speichern.",
        )
    override val account =
        AccountStrings(
            connected = "Mit Basetool verbunden",
            disconnected = "Nicht mit Basetool verbunden",
            disconnect = "Vom Basetool trennen",
            disconnectTitle = "Vom Basetool trennen",
            disconnectBody =
                "Die gespeicherte Anmeldung wird zurückgezogen und vom Rechner gelöscht. Beim " +
                    "nächsten Senden wird die Freigabe erneut abgefragt.",
            disconnectConfirm = "Trennen",
        )
    override val sync =
        SyncStrings(
            button = "Blueprints synchronisieren",
            consentTitle = "Blueprints synchronisieren",
            consentBody =
                "Die Blueprints des gewählten Spielkontos werden direkt in „Meine Blueprints“ " +
                    "eingetragen — ohne Prüfung im Browser. Der Abgleich fügt nur hinzu, was dort noch " +
                    "fehlt; er entfernt nie etwas. Was du im Basetool gelöscht hast, wird nur auf deine " +
                    "ausdrückliche Bestätigung wieder hinzugefügt. Rückgängig machen kannst du jeden " +
                    "Abgleich im Basetool unter „Verbundene Anwendungen“. Beim ersten Mal meldest du " +
                    "dich einmal neu an, weil der Abgleich eine zusätzliche Berechtigung braucht.",
            consentConfirm = "Einschalten und synchronisieren",
            workingTitle = "Synchronisiere",
            checkingAccount = "Prüfe, ob das Spielkonto zu deinem Basetool-Konto gehört…",
            syncing = "Gleiche deine Blueprints mit dem Basetool ab…",
            mismatchTitle = "Anderes Spielkonto?",
            mismatchBody = { handle ->
                "Laut deinem Basetool-Profil gehört das Spielkonto „$handle“ nicht zu dir. Wenn die " +
                    "Logs von einem anderen Konto stammen, wähle in der Zusammenfassung dein eigenes " +
                    "Konto aus. Nur wenn es wirklich deins ist, trotzdem synchronisieren — und das " +
                    "RSI-Handle im Basetool-Profil korrigieren."
            },
            mismatchContinue = "Trotzdem synchronisieren",
            unconfirmedTitle = "Ist das dein Spielkonto?",
            unconfirmedBody = { handle ->
                "In deinem Basetool-Profil ist kein RSI-Handle hinterlegt, deshalb kann das Basetool " +
                    "nicht prüfen, ob das Spielkonto „$handle“ zu dir gehört. Synchronisiere nur, wenn es " +
                    "deins ist — und trage dein RSI-Handle im Basetool-Profil ein, dann entfällt diese Frage."
            },
            unconfirmedContinue = "Ja, es ist meins",
            resultTitle = "Synchronisiert",
            resultAdded = { added, owned ->
                "$added Blueprint(s) neu in „Meine Blueprints“ eingetragen, $owned waren schon da."
            },
            resultNothing = "Das gewählte Spielkonto hat keine Blueprints — es gibt nichts abzugleichen.",
            resultRemovedElsewhere = { n ->
                "$n Blueprint(s) hast du im Basetool oder in einem anderen Programm entfernt. Sie " +
                    "wurden nicht wieder hinzugefügt:"
            },
            overrideButton = "Trotzdem hinzufügen",
            resultUnmatched = { n -> "$n Name(n) kennt das Basetool nicht — bitte im Web importieren:" },
            resultAmbiguous = { n -> "$n Name(n) passen auf mehrere Blueprints — bitte im Web importieren:" },
            resultRefused = { n -> "$n Blueprint(s) wurden abgelehnt:" },
        )
}

/** English catalogue — full parity with [StringsDe]. */
object StringsEn : Strings {
    override val tabStart = "Start"
    override val tabBlueprints = "Blueprints"
    override val tabRefinery = "Refinery"
    override val bpStepOverline: (Int) -> String = { n -> "Blueprints · step $n / 3" }
    override val rfStepOverline: (Int) -> String = { n -> "Refinery · step $n / 5" }
    override val cancel = "Cancel"
    override val close = "Close"
    override val footerManual = "Manual"

    override val startTitle = "Basetool SC Extractor"
    override val startSubtitle = "Extracts Star Citizen data locally and produces JSON files for the basetool — sent only when you choose to."
    override val startChooseWorkflow = "Choose a workflow"
    override val startLocalNote = "Both workflows run locally; data leaves your machine only if you send it to the basetool."
    override val startOpen = "Open →"
    override val bpCardTitle = "Blueprints"
    override val bpCardDesc = "Reads the received blueprints from the Game.log files and writes them as JSON."
    override val bpCardInputHint = "Game.log"
    override val bpCardBullets = listOf(
        "Input: Game.log + logbackups",
        "Output: blueprints.json",
        "Read-only · no AI required",
    )
    override val rfCardTitle = "Refinery"
    override val rfCardDesc = "Reads SETUP screenshots with OCR and produces a RefineryExtract JSON."
    override val rfCardInputHint = "Screenshots · OCR"
    override val rfCardBullets = listOf(
        "Input: screenshots (one folder = one order)",
        "Output: RefineryExtract.json",
        "Local OCR · optional checks via Ollama",
    )
    override val unofficialChip = "Unofficial fan tool"

    override val updTitle = "Update available"
    override val updBody: (String, String) -> String = { new, current -> "Version $new has been released on GitHub — installed is v$current." }
    override val updSize: (String) -> String = { mb -> "≈ $mb MB" }
    override val updInstall = "Download & install"
    override val updLater = "Later"
    override val updDownloading = "Downloading update…"
    override val updInstalling = "Installer launched — the app will close now and reopen automatically after the update. The update file is deleted automatically afterwards."
    override val updFailed: (String) -> String = { msg -> "Update failed: $msg" }
    override val updRetry = "Try again"

    override val bpSteps = listOf("Setup", "Extract", "Summary")
    override val bpAgain = "Again"
    override val bpCtaExport = "Export as JSON"
    override val bpConfigSubtitle = "Pick source and target, then extract."
    override val bpRunningTitle = "Extraction running"
    override val bpSummaryTitle = "Summary"
    override val bpFootReadOnly = "Read-only · sent only when you choose to."
    override val bpFootAnchored = "Anchored on the \"Added notification\" line — each blueprint is counted exactly once."
    override val bpCtxTitle = "What gets read"
    override val bpCtxItems = listOf(
        "Game.log in the channel folder",
        "Every logbackups\\*.log (plus a HOTFIX folder next to it)",
        "Or an archive folder of loose *.log files",
        "Blueprint notifications only — nothing else",
    )
    override val bpCtxLastRun = "Last run"
    override val bpCtxNoRun = "No run in this session yet."
    override val bpSumSuccessTitle = "Export written successfully"
    override val bpSumSuccessDetail: (Int, Int) -> String = { count, files -> "$count blueprint(s) · $files log(s) scanned" }
    override val bpSumRetentionNote =
        "This read what is still on disk: Star Citizen prunes old logs. Extract regularly and you " +
            "lose nothing — sessions already pruned cannot be recovered later."
    override val bpSumZeroTitle = "No blueprints in the logs that were read"
    override val bpSumZeroBody =
        "That is the normal case when no blueprints were received in these sessions — and Star " +
            "Citizen prunes old logs eventually. If you are sure you received some: the log " +
            "message is translated, and your installation's language file is read to match it. " +
            "Get in touch with an example line if it still comes up empty."
    override val bpSumZeroLanguage: (String) -> String = { lang -> "Game language per user.cfg: $lang" }
    override val bpSumZeroLabelMissing: (String) -> String = { lang ->
        "The language file \"$lang\" has no blueprint text — notifications in that language cannot " +
            "be recognised. Update the language pack or switch the game language."
    }
    override val bpLabelChannelFolder = "Star Citizen channel folder"
    override val bpPlaceholderChannel = "e.g. C:\\Program Files\\Roberts Space Industries\\StarCitizen\\LIVE"
    override val bpLabelOutputJson = "Output JSON (target)"
    override val bpPlaceholderOutput = "e.g. …\\Documents\\blueprints.json"
    override val browse = "Browse…"
    override val bpPickerChannelTitle = "Choose channel folder"
    override val bpPickerChannelConfirm = "Select this folder"
    override val bpPickerSaveTitle = "Choose output JSON file"
    override val bpPickerSaveConfirm = "Save"
    override val bpCta = "Extract blueprints"
    override val bpHintReadsLogs =
        "Reads the Game.log in this folder and every log in its \"logbackups\" subfolder — " +
            "or loose *.log files if you pick an archive folder."
    override val bpHintFolderMissing = "Folder does not exist."
    override val bpHintWrongFolder = "Folder found, but neither Game.log/logbackups nor any *.log files in it."
    override val bpHintValidFolder: (String) -> String = { found -> "Valid channel folder ($found detected)." }
    override val bpHintArchiveFolder: (Int) -> String = { count ->
        "Archive folder with $count loose log file(s) — read like a \"logbackups\" folder."
    }
    override val bpSiblingChannelNote: (String) -> String = { name ->
        "$name folder found next to it — its logs are read as well."
    }
    override val bpHintChannelSuggestion: (String) -> String = { path -> "Did you mean $path?" }
    override val bpErrSelectChannel = "Please select a channel folder."
    override val bpErrFolderNotFound: (String) -> String = { path -> "Folder not found: $path" }
    override val bpErrSelectOutput = "Please provide a target path for the JSON."
    override val bpErrOutputIsFolder = "The target path is a folder — please provide a file name."
    override val bpErrOutputParentNotWritable = "The target folder cannot be created or written to."
    override val bpErrOutputFileReadOnly = "The target file is read-only."
    override val bpStatusFixFields = "Please correct the highlighted fields."
    override val bpStatusSearching = "Searching log files…"
    override val bpStatusEvaluating = "Evaluating…"
    override val bpStatusProcessing: (Int, Int, String) -> String = { done, total, label -> "Processing file $done/$total: $label" }
    override val bpStatusNoLogs = "No Game.log, no \"logbackups\" folder and no loose *.log files found."
    override val bpStatusAllSkipped: (Int) -> String = { count -> "No log file readable — $count file(s) skipped." }
    override val bpSkippedNote: (Int, String) -> String = { count, names -> "$count log(s) skipped (unreadable): $names" }
    override val bpToastNoLogsTitle = "No logs found"
    override val bpToastNoLogsBody = "No Game.log was found in the channel folder."
    override val bpStatusDone: (Int, Int, String) -> String = { count, files, path -> "Done: $count blueprint(s) from $files file(s) written to $path" }
    override val bpToastDoneTitle = "Done"
    override val bpToastDoneBody: (Int) -> String = { count -> "$count blueprint(s) saved." }
    override val bpStatusError: (String) -> String = { msg -> "Error: $msg" }
    override val bpToastErrorTitle = "Error"
    override val settingsError = "Settings"
    override val settingsRead = "Settings could not be read. The app is using defaults."
    override val settingsCorrupt = "Settings were damaged. A backup is stored next to config.json. Please review the defaults and sync settings."
    override val settingsWrite = "Settings could not be saved. Check free disk space and write permissions."
    override val localGateway: (String) -> String = { "Local destination for sending and syncing: $it" }
    override val unknownError = "Unknown error"
    override val bpShowInFolder = "Show in folder"
    override val bpOpenJson = "Open JSON"
    override val cannotOpen: (String, String) -> String = { name, msg -> "Could not open \"$name\": $msg" }
    override val bpSummaryPlayers = "Game account:"
    override val bpSummaryNoPlayer = "(none detected)"
    override val bpAccountUnknown = "(no login line)"
    override val bpAccountDetail: (Int, Int) -> String = { files, count -> "$files log(s) · $count" }
    override val bpAccountHint =
        "The logs come from several game accounts. Only the selected account's blueprints are " +
            "saved and sent."
    override val bpSummaryByCategory = "Blueprints by category:"
    override val bpSummaryRecent = "Most recently received blueprints:"

    override val rfSteps = listOf("Preflight", "Images", "Extraction", "Review", "Export")
    override val back = "Back"
    override val rfRemoveImage = "Remove image"

    override val rfPreflightTitle = "Preflight & setup"
    override val rfPreflightSubtitle = "Built-in text recognition runs locally without Ollama or a dedicated GPU."
    override val rfOcrTitle = "PP-OCRv6 Small · optional AI checks"
    override val rfOcrHint = "For uncertain rows the app can send the cropped panel to Ollama on this PC. With both models enabled, the second checks unresolved cases only."
    override val rfOcrPrimary = "Qwen3-VL (8B or 4B depending on hardware)"
    override val rfOllamaCardTitle = "Ollama runtime"
    override val rfLocalOnly = "Only local addresses are allowed. Example: http://localhost:11434"
    override val rfEndpointLabel = "Endpoint"
    override val rfModelLabel = "Model"
    override val rfChecking = "Checking…"
    override val rfOllamaReady = "Reachable · model present · ready."
    override val rfOllamaModelMissing: (String) -> String = { model -> "Model \"$model\" is not installed." }
    override val rfPullCta = "Pull"
    override val rfPullProgress: (String) -> String = { status -> "Pulling model… $status" }
    override val rfPullFailed: (String) -> String = { msg -> "Model download failed: $msg" }
    override val rfVerifyLabel = "Second check"
    override val rfVerifyOff = "off"
    override val rfVerifyOffer: (String, String) -> String = { model, size ->
        "\"$model\" ($size) checks unresolved rows. Download it or turn off the second check."
    }
    override val rfVerifyPullCta = "Pull second check"
    override val rfModelUnneeded: (String, String) -> String = { model, size ->
        "\"$model\" ($size) is no longer needed by the extractor on this PC."
    }
    override val rfModelUpdate: (String, String) -> String = { model, size ->
        "A new version of \"$model\" is available ($size)."
    }
    override val rfUpdateCta = "Update"
    override val mupTitle = "AI model update available"
    override val mupBody: (String, String) -> String = { model, size ->
        "A new version of \"$model\" is available for the refinery recognition ($size). Ollama downloads it locally."
    }
    override val rfRemoveCta = "Remove"
    override val rfRemoveConfirm: (String) -> String = { model ->
        "Delete \"$model\" from Ollama? Other programs that use it will have to pull it again."
    }
    override val rfRemoveConfirmCta = "Delete"
    override val rfRemoving: (String) -> String = { model -> "Removing \"$model\"…" }
    override val rfRemoveFailed: (String, String) -> String = { model, msg -> "Could not remove \"$model\": $msg" }
    override val rfOllamaUnreachable = "Ollama is not reachable."
    override val rfInstallHint1 = "1. Download and install Ollama from ollama.com."
    override val rfInstallHint2 = "2. Start \"ollama serve\" (default port 11434), then re-check."
    override val rfRetry = "Re-check"
    override val rfHardwareCardTitle = "Hardware preflight"
    override val rfGpuRow = "GPU"
    override val rfVramRow = "VRAM"
    override val rfRamRow = "RAM"
    override val rfUnknown = "unknown"
    override val rfAutoModelChip: (String) -> String = { model -> "Auto-selected: $model" }
    override val rfTierCpu = "CPU"
    override val rfTierMin = "MIN 8 GB"
    override val rfTierRecommended = "REC 12 GB+"
    override val rfTierAboveRecommended = "Recommended GPU tier reached."
    override val rfTierMinimumInfo = "8 GB tier · the compact version is recommended for Qwen3-VL."
    override val rfTierBelowMinimum = "Below the minimum tier — choose a fallback:"
    override val rfFallbackLowVram: (String) -> String = { model -> "Low-VRAM model ($model)" }
    override val rfFallbackCpu: (Int) -> String = { eta -> "CPU mode — works, but slow (≈ ${eta}s per image)" }
    override val rfScRunningWarning = "Star Citizen is running — the VLM and the game share GPU/VRAM. Close SC for a safe extraction."
    override val rfScAcknowledge = "Continue anyway"
    override val rfScNotRunning = "Star Citizen is not running — GPU free."
    override val rfThrottleNote = "Throttling on · one image at a time."
    override val rfEtaPerImage: (Int) -> String = { s -> "≈ ${s}s per image" }
    override val rfCtaToImages = "Next: load images"

    override val help = "Help"
    override val helpTitle = "Help — requirements & installation"
    override val helpSubtitle = "What the image recognition needs and how to set up the software."
    override val helpSec1Title = "How the image recognition works"
    override val helpSec1Body = "Built-in OCR reads text and numbers using local neural networks. Switches are evaluated from the image. You can enable one or two vision models to check uncertain rows."
    override val helpSec2Title = "Hardware for optional AI checks"
    override val helpSec2Body = "The app selects a Qwen3-VL size based on graphics memory. Qwen3.5 also requires sufficient memory when used alone."
    override val helpTierRows = listOf(
        listOf("Recommended", "≥ 12 GB VRAM", "qwen3-vl:8b", "≈ 4–5 s / image"),
        listOf("Minimum", "≥ 8 GB VRAM", "qwen3-vl:4b", "≈ 4 s / image"),
        listOf("Below", "CPU mode", "qwen3-vl:4b", "≈ 30 s / image (slow)"),
    )
    override val helpSec3Title = "Optional · install Ollama"
    override val helpStep1Title = "Download & install Ollama"
    override val helpStep1Body = "Download Ollama from the official site and install it."
    override val helpStep2Title = "Start the Ollama service"
    override val helpStep2Body = "Starts the local service on port 11434 (usually runs automatically after install)."
    override val helpStep3Title = "Pull the vision model"
    override val helpStep3Body = "Downloads the model once (~6 GB). Or just let the app do it — the preflight detects a missing model and pulls it on click with a progress bar."
    override val helpInfoTitle = "No separate Java/Python needed"
    override val helpInfoBody = "The app includes OCR and its runtime. Only optional checks require Ollama."
    override val helpSec4Title = "Tips for good results"
    override val helpTips = listOf(
        listOf("Close Star Citizen first", "The VLM and the game share GPU/VRAM — with SC running you risk stutter and slow extraction."),
        listOf("Press \"GET QUOTE\", then screenshot", "Before the quote the panel shows no yield, cost or duration — such captures are flagged incomplete."),
        listOf("1 folder = 1 order", "Put all screenshots of one order (including scrolled partials) in one folder — the app stitches them."),
        listOf("Resolution 1080p to 8K", "Ultrawide too; alternatively a manually cropped panel image (detected as \"pre-cropped\")."),
    )
    override val helpMore = "More at ollama.com"
    override val helpGotIt = "Got it"

    override val rfImagesTitle = "Load images"
    override val rfImagesSubtitle = "1 folder = 1 order — put all screenshots of the same order into one folder. Press GET QUOTE in-game before capturing."
    override val rfFolderLabel = "Screenshot folder"
    override val rfPickFolder = "Choose folder"
    override val rfPickerImagesTitle = "Choose screenshot folder"
    override val rfPickerImagesConfirm = "Select this folder"
    override val rfNoImagesInFolder = "No PNG/JPG images found in this folder."
    override val rfStatImages = "Images"
    override val rfStatSelected = "Selected"
    override val rfStatOrder = "Order"
    override val rfStatResolution = "Resolution"
    override val rfStatModel = "Model"
    override val rfSelectAll = "Select all"
    override val rfDeselectAll = "Deselect all"
    override val rfCropTagAuto = "vlm"
    override val rfCropTagPre = "pre-cropped"
    override val rfPasteDropHint = "Ctrl+V pastes an image from the clipboard (e.g. the snipping tool) — images can also be dragged & dropped here."
    override val rfWatchClipboard =
        "Watch the clipboard — every new image (e.g. PrtScn in the game) is taken in automatically, without switching to the tool"
    override val rfCaptureAberrationTitle = "Turn off chromatic aberration before capturing"
    override val rfCaptureAberrationHint = "Set the slider to 0 in Star Citizen's graphics settings before taking the screenshots — the colour fringing makes digits ambiguous for the model and cannot be removed afterwards."
    override val rfCaptureFramingTitle = "Capture head-on and at the highest resolution"
    override val rfCaptureFramingHint = "Look straight at the screen (not from an angle/side) and capture at your monitor's highest available resolution — warped or low-resolution digits read unreliably. 4K isn't required, but the higher the resolution, the more reliable the read."
    override val rfLowResNote: (Int) -> String = { n -> "$n image(s) are low-resolution (not a full-screen capture) — for reliable digits, re-capture full-screen at the highest resolution." }
    override val rfTempNote = "Images pasted without a selected folder go to a temporary folder that is deleted on exit."
    override val rfCtaStartExtraction = "Start extraction"

    override val rfExtractTitle = "Extraction"
    override val rfImageOf: (Int, Int) -> String = { done, total -> "Image $done / $total" }
    override val rfConsoleTitle = "Console"
    override val rfCancel = "Cancel"
    override val rfCancelled = "Extraction cancelled."
    override val rfUnquotedWarning = "Screenshot captured before GET QUOTE — yields/cost are missing. Press GET QUOTE in-game and capture again."
    override val rfAllUnquotedNotice = "Every image is in the GET-QUOTE state — the export will be flagged as an un-quoted order in the basetool."
    override val rfExtractionFailed: (String) -> String = { msg -> "Extraction failed: $msg" }
    override val rfEtaRemaining: (Int) -> String = { s -> "≈ ${s}s remaining" }
    override val rfCtaToReview = "Next: review"
    override val rfCtaToExport = "Continue to export"

    override val rfReviewTitle = "Review & confirmation"
    override val rfReviewSubtitle = "Review the extracted values and correct them where needed (✎) — nothing is saved until the basetool import."
    override val rfBadgeLayout: (Int) -> String = { pct -> "Layout $pct %" }
    override val rfFlaggedWarnings: (Int) -> String = { n -> "$n finding(s) — please review." }
    override val rfNoFlags = "No findings."
    override val rfHdrLocation = "Location"
    override val rfHdrMethod = "Method"
    override val rfHdrCost = "Total cost"
    override val rfHdrDuration = "Duration"
    override val rfMissingValue = "missing"
    override val rfColMaterial = "Material"
    override val rfColQuality = "Quality"
    override val rfColInput = "Input"
    override val rfColYield = "Yield"
    override val rfColRefine = "Refine"
    override val rfColConfidence = "Confidence"
    override val rfWarningLabel: (String) -> String = { warning ->
        when (warning) {
            "UNQUOTED_ORDER" -> "Un-quoted order (captured before GET QUOTE)"
            "SUM_MISMATCH" -> "Visible quantities exceed the TO REFINE total"
            "SCROLL_GAP" -> "Part of the material list is missing. Add an overlapping screenshot."
            "IMPLAUSIBLE_CELL" -> "At least one cell is implausible (non-numeric)"
            "REFINE_CORRECTED" -> "Refine toggle corrected from the YIELD column"
            "VERIFY_CORRECTED" -> "Quantity or yield corrected after cross-checking — please verify"
            "VERIFY_MISMATCH" -> "Cross-check: models disagree — review the flagged rows"
            "CTA_MISMATCH" -> "Button label contradicts the quote state — check the header"
            "YIELD_RATIO_OUTLIER" -> "Yield/quantity doesn't fit this material's other rows — check the digits"
            "STITCH_CONTESTED" -> "Row read differently across screenshots — check the value"
            "CHECKSUM_REPAIRED" -> "A QTY digit was auto-corrected from the TO REFINE total — please verify"
            "YIELD_REPAIRED" -> "A yield digit was auto-corrected from the material yield rate — please verify"
            "YIELD_OCR_REPAIRED" -> "A yield digit was corrected via the OCR cross-read (confirmed by the material rate) — please verify"
            "OCR_REVIEW" -> "Uncertain OCR result – check highlighted rows and completeness"
            "OCR_RECHECKED" -> "Value corrected after OCR recheck — please verify"
            "DIGIT_CORRECTED" -> "Digit corrected from its shape — please verify"
            "OCR_CORRECTED" -> "Quality corrected by a majority of main model, second check and OCR — please verify"
            "OCR_CONTESTED" -> "Quality: models/OCR disagree with no majority — review the flagged row"
            "QTY_OCR_CONTESTED" -> "A refine-OFF row's quantity: OCR reads it differently than the model — review the flagged row"
            "TO_REFINE_CONTESTED" -> "TO REFINE total (the checksum anchor) is disputed by OCR/the verify model — check the header"
            "GLYPH_VETOED" -> "A digit correction was held back: the digit shapes in the image show the value as read — review the flagged row"
            else -> warning
        }
    }
    override val rfManualNote = "Stays manual — complete in the basetool: owner · mission · other costs · ore sales · start."
    override val rfRecaptureHint = "Some values uncertain? Use Back to the images, re-capture the order closer/larger and head-on (new screenshots are ingested automatically) and extract again."
    override val rfEditRow = "Edit row"
    override val rfEditApply = "Apply"
    override val rfEditCancel = "Discard"
    override val rfEditRevert = "Restore the read value"
    override val rfEditedTag = "manual"
    override val rfUnsavedTitle = "Unsaved correction"
    override val rfUnsavedBody = "A row or field is still in edit mode and hasn't been confirmed with “Apply” (✓). " +
        "If you continue now, that correction will be lost."
    override val rfUnsavedDiscard = "Discard & continue"
    override val rfUnsavedBack = "Back to editing"
    override val rfWarningResolved = "resolved by correction"
    override val rfAllWarningsResolved = "All findings resolved by corrections."
    override val rfCtaExport = "Export as JSON"
    override val rfPickerExportTitle = "Save RefineryExtract JSON"
    override val rfPickerExportConfirm = "Save"
    override val rfExportFailed: (String) -> String = { msg -> "Export failed: $msg" }

    override val rfExportTitle = "Export & upload"
    override val rfExportSuccess: (String) -> String = { path -> "RefineryExtract JSON written: $path" }
    override val rfSendBlockedMissingQty: (Int) -> String = { n ->
        "Cannot send: $n row(s) have no quantity read. Correct the affected rows in the review step (✎) " +
            "or re-capture the screenshots at a higher resolution."
    }
    override val rfSendBlockedNoGoods =
        "Cannot send: the order contains no goods row at all. The basetool only accepts orders with at " +
            "least one row. Use a screenshot that shows the full goods list and run the extraction again."
    override val rfSendBlockedNoSourceImages =
        "Cannot send: the order has no source screenshot attached. The basetool requires at least one as " +
            "provenance. Start the extraction again with the screenshots."
    override val rfUploadCardTitle = "Upload into the basetool"
    override val rfUploadSteps = listOf(
        "1. Open the basetool → Fleet & Logistics → Refinery.",
        "2. Choose \"New Order\", then \"Import from screenshot extract (JSON)\".",
        "3. Pick the exported JSON file.",
        "4. Review the pre-filled form, complete it and save.",
    )
    override val rfProvenanceTitle = "Provenance"
    override val rfProvTool = "Tool"
    override val rfProvVersion = "Version"
    override val rfProvModel = "Model"
    override val rfProvSchema = "Schema"
    override val rfProvPanel = "Panel"
    override val rfProvGenerated = "Generated"
    override val rfNewExtraction = "New extraction"

    override val pickerComputer = "Computer"
    override val pickerParentFolder = "Parent folder"
    override val pickerFilter = "Filter…"
    override val pickerNewFolder = "New folder"
    override val pickerCreate = "Create"
    override val pickerQuickAccess = "Quick access"
    override val pickerDrives = "Drives"
    override val pickerHome = "Home"
    override val pickerDocuments = "Documents"
    override val pickerDesktop = "Desktop"
    override val pickerDownloads = "Downloads"
    override val pickerColName = "Name"
    override val pickerColSize = "Size"
    override val pickerColModified = "Modified"
    override val pickerFolderType = "Folder"
    override val pickerEmpty = "This folder is empty."
    override val pickerNoMatch = "No match."
    override val pickerDenied = "No access to this folder."
    override val pickerLoading = "Loading…"
    override val pickerShowing: (String) -> String = { pattern -> "Showing: $pattern" }
    override val pickerSelected = "Selected"
    override val pickerFileName = "File name"
    override val pickerOverwrite = "File already exists — will be overwritten."
    override val pickerInvalidName = "Invalid file name."
    override val pickerCreateFailed = "Could not create the folder."
    override val pickerPathPlaceholder = "Type or paste a path…"
    override val pickerPathNotFound = "Path does not exist or is not reachable."
    override val pickerClearPath = "Clear path"
    override val send =
        SendStrings(
            button = "Send to basetool",
            consentTitle = "Send to basetool",
            consentBody =
                "The generated JSON file is sent over an encrypted connection to your own basetool " +
                    "account (blueprint names, or the amounts/balances read — no player handle, no " +
                    "folder or file names). The basetool page then opens pre-filled — nothing is saved " +
                    "until you review it there. Images and logs never leave your machine.",
            consentConfirm = "Send",
            labelTitle = "Name of this installation",
            labelHint =
                "This PC appears under this name in the basetool's “Connected applications”, where you " +
                    "can also disconnect it. At most 40 characters: letters, digits, spaces, - _ and .",
            labelInvalid =
                "Please use 1–40 letters, digits, spaces, - _ and . (not starting with a space).",
            defaultLabel = "Windows PC",
            authTitle = "Confirm in the browser",
            authBody =
                "We opened your browser. Sign in (if needed), enter the code shown below there and " +
                    "approve. Only ever enter a code this app is showing you right now.",
            authCodeLabel = "Code:",
            authCopyCode = "Copy code",
            authCodeCopied = "Copied",
            authOpenBrowser = "Open browser again",
            authKeyUpgrade =
                "One-time sign-in after the update: your saved sign-in is now protected by a key " +
                    "Windows will not hand out, so a copied sign-in is useless on any other computer. " +
                    "Your previous sign-in was signed out and deleted for this.",
            authScopeUpgrade =
                "One-time sign-in: the extractor now talks to the basetool's new exchange interface (or " +
                    "you just switched on the direct sync), and your sign-in needs new permissions for " +
                    "it. Your previous sign-in was signed out and deleted.",
            waiting = "Waiting for approval…",
            inProgress = "Sending to basetool…",
            resultTitle = "Sent",
            resultBody = "Your data is waiting in basetool. Open the page to review and save it.",
            openInBasetool = "Open in basetool",
            saveLocally = "Save as JSON instead",
            error = { msg -> "Send failed: $msg" },
            errorClientNotAllowed = { msg ->
                "Send refused: the basetool only accepts data from approved programs, and this one is " +
                    "not on the list. Trying again will not change that. Please use an official build " +
                    "of the Basetool SC Extractor (see the GitHub releases) and contact @greluc if you " +
                    "believe it should be approved.\n\nBasetool said: $msg"
            },
            errorVersionUnsupported = { msg ->
                "Send refused: this version of the SC Extractor is too old. Please update to the latest " +
                    "version (start screen or GitHub releases).\n\nBasetool said: $msg"
            },
            errorRevoked = { msg ->
                "Send refused: this connection was disconnected in the basetool's “Connected " +
                    "applications”. The saved sign-in was deleted; you sign in again on the next " +
                    "send.\n\nBasetool said: $msg"
            },
            errorScopeMissing = { msg ->
                "Send refused: this function is not enabled for the SC Extractor in the basetool right " +
                    "now, or you did not confirm it when signing in. Please try again later or ask " +
                    "@greluc.\n\nBasetool said: $msg"
            },
            errorNoPersistentKey =
                "Sending is not possible on this computer: Windows offers no key storage where the " +
                    "extractor can keep its sign-in key permanently and non-exportable. Save the data as " +
                    "JSON instead and import it in the basetool.",
            errorTokenNotBound =
                "Send failed: the sign-in did not return a token bound to this computer. Please try " +
                    "again later or tell @greluc.",
            errorClockSkew = { seconds, msg ->
                val direction = if (seconds < 0) "fast" else "slow"
                "Send failed: your system clock is about ${abs(seconds)} seconds $direction. Sign-in " +
                    "is only accepted within a narrow window of a few seconds, so it fails. Please " +
                    "synchronise the clock under Settings → Time & language → Date & time and try " +
                    "again.\n\nServer said: $msg"
            },
            errorUnauthenticated =
                "Send failed: the basetool did not accept the sign-in, not even after renewing it. Please " +
                    "try again later; if that does not help, use “Disconnect from basetool” and sign in " +
                    "again on the next send.",
            errorTermsNotAccepted =
                "Send refused: you have not accepted the basetool's current terms yet. Please open the " +
                    "basetool in the browser, accept them and send again.",
            errorPendingApproval =
                "Send refused: your basetool registration is still waiting for approval. You can send " +
                    "once it is approved.",
            errorAccountRefused =
                "Send refused: your basetool account may not do this. Trying again will not change " +
                    "that — please ask @greluc or the organisation's leadership.",
            errorSlowDown = { seconds ->
                "The basetool asks for a pause: too many requests in a short time. Please try again " +
                    (if (seconds != null) "in about $seconds seconds." else "in a moment.")
            },
            errorQuota = { seconds ->
                "Today's transfer quota is used up. Please try again " +
                    (if (seconds != null) "in about ${(seconds + 3599) / 3600} hour(s)." else "tomorrow.")
            },
            errorUnavailable = { seconds ->
                "The basetool cannot be reached right now. Please try again " +
                    (if (seconds != null) "in about $seconds seconds." else "in a moment.")
            },
            errorRejected = { msg ->
                "Send refused: the data does not match the basetool's format. Please save it as JSON " +
                    "instead and tell @greluc.\n\nBasetool said: $msg"
            },
            errorTooManyItems = { n ->
                "Not sent: $n blueprints are more than one import can take (at most 2000). Please use " +
                    "“Sync blueprints” instead."
            },
            errorReference = { ref -> "Reference for a report: $ref" },
            errorBackOff = { seconds ->
                "Not sent yet: after a failure the extractor waits before it tries again. Please try " +
                    "again in about $seconds seconds."
            },
            errorLoginNotReady =
                "Not possible yet: the basetool's sign-in is not switched on for this version. That is " +
                    "briefly the case while the new interface is rolled out. Please try again later — " +
                    "until then you can save the data as JSON.",
        )
    override val account =
        AccountStrings(
            connected = "Connected to basetool",
            disconnected = "Not connected to basetool",
            disconnect = "Disconnect from basetool",
            disconnectTitle = "Disconnect from basetool",
            disconnectBody =
                "The saved login is revoked and removed from this machine. The next send will ask " +
                    "for approval again.",
            disconnectConfirm = "Disconnect",
        )
    override val sync =
        SyncStrings(
            button = "Sync blueprints",
            consentTitle = "Sync blueprints",
            consentBody =
                "The selected game account's blueprints are written straight into “My blueprints” — " +
                    "without a review in the browser. The sync only adds what is missing there; it " +
                    "never removes anything. What you deleted in the basetool is only added back when " +
                    "you confirm it. You can undo any sync in the basetool under “Connected " +
                    "applications”. The first time you sign in once more, because the sync needs an " +
                    "additional permission.",
            consentConfirm = "Switch on and sync",
            workingTitle = "Syncing",
            checkingAccount = "Checking that the game account belongs to your basetool account…",
            syncing = "Comparing your blueprints with the basetool…",
            mismatchTitle = "A different game account?",
            mismatchBody = { handle ->
                "According to your basetool profile, the game account “$handle” is not yours. If the " +
                    "logs come from another account, select your own account in the summary. Only if " +
                    "it really is yours, sync anyway — and correct the RSI handle in your basetool profile."
            },
            mismatchContinue = "Sync anyway",
            unconfirmedTitle = "Is this your game account?",
            unconfirmedBody = { handle ->
                "Your basetool profile holds no RSI handle, so the basetool cannot check whether the game " +
                    "account “$handle” is yours. Only sync if it is yours — and add your RSI handle to your " +
                    "basetool profile, then this question goes away."
            },
            unconfirmedContinue = "Yes, it is mine",
            resultTitle = "Synced",
            resultAdded = { added, owned -> "$added blueprint(s) added to “My blueprints”, $owned were already there." },
            resultNothing = "The selected game account has no blueprints — there is nothing to sync.",
            resultRemovedElsewhere = { n ->
                "You removed $n blueprint(s) in the basetool or another program. They were not added back:"
            },
            overrideButton = "Add anyway",
            resultUnmatched = { n -> "The basetool knows no blueprint for $n name(s) — please import them on the web:" },
            resultAmbiguous = { n -> "$n name(s) fit several blueprints — please import them on the web:" },
            resultRefused = { n -> "$n blueprint(s) were refused:" },
        )
}

/** Resolve the catalogue for a language. */
fun stringsFor(lang: Lang): Strings = if (lang == Lang.DE) StringsDe else StringsEn

/**
 * Composition-local carrying the active string catalogue. Provided once at the window root by
 * `guiMain` (driven by the title-bar DE/EN toggle); every composable reads `LocalStrings.current`
 * instead of hardcoding text.
 */
val LocalStrings = staticCompositionLocalOf<Strings> { StringsDe }
