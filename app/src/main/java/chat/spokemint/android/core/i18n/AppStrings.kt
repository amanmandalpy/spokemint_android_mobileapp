package chat.spokemint.android.core.i18n

data class AppCopy(
    val appName: String = "Spokemint",
    val heroTitle: String,
    val heroSubtitle: String,
    val textChat: String,
    val voiceChat: String,
    val videoChat: String,
    val startText: String,
    val startVoice: String,
    val startVideo: String,
    val endText: String,
    val endVoice: String,
    val endVideo: String,
    val nextUser: String,
    val searchingPeer: String,
    val onlineNow: String,
    val ageGateTitle: String,
    val ageGateConfirm: String,
    val typeMessageHint: String,
    val reportTitle: String,
    val blockUser: String,
    val settingsTitle: String
)

object AppStrings {
    val supportedLanguages = listOf(
        "en" to "English",
        "hi" to "हिन्दी",
        "es" to "Español",
        "pt" to "Português",
        "fr" to "Français",
        "de" to "Deutsch",
        "ar" to "العربية",
        "ja" to "日本語",
        "ko" to "한국어",
        "zh" to "中文",
        "bn" to "বাংলা",
        "id" to "Bahasa Indonesia",
        "ru" to "Русский"
    )

    fun isRtl(langCode: String): Boolean = langCode.lowercase().startsWith("ar")

    fun forLanguage(langCode: String): AppCopy {
        val code = langCode.lowercase().take(2)
        return when (code) {
            "hi" -> AppCopy(
                heroTitle = "दुनिया भर के नए लोगों से मिलें",
                heroSubtitle = "18+ वयस्कों के लिए सुरक्षित, गुमनाम और रियल-टाइम टेक्स्ट, वॉइस और वीडियो चैट।",
                textChat = "टेक्स्ट चैट",
                voiceChat = "वॉइस कॉल",
                videoChat = "वीडियो कॉल",
                startText = "टेक्स्ट चैट शुरू करें",
                startVoice = "वॉइस कॉल शुरू करें",
                startVideo = "वीडियो कॉल शुरू करें",
                endText = "टेक्स्ट समाप्त करें",
                endVoice = "वॉइस समाप्त करें",
                endVideo = "वीडियो समाप्त करें",
                nextUser = "अगला",
                searchingPeer = "कम्पैटिबल पार्टनर खोजा जा रहा है...",
                onlineNow = "ऑनलाइन",
                ageGateTitle = "18+ आयु सत्यापन आवश्यक है",
                ageGateConfirm = "पुष्टि करें और प्रवेश करें",
                typeMessageHint = "सभ्य संदेश लिखें...",
                reportTitle = "रिपोर्ट करें",
                blockUser = "ब्लॉक करें",
                settingsTitle = "सेटिंग्स और सर्वर"
            )
            "ar" -> AppCopy(
                heroTitle = "تعرّف على أشخاص جدد حول العالم",
                heroSubtitle = "محادثات نصية وصوتية ومرئية فورية ومجهولة للبالغين 18+.",
                textChat = "دردشة نصية",
                voiceChat = "مكالمة صوتية",
                videoChat = "مكالمة فيديو",
                startText = "بدء الدردشة النصية",
                startVoice = "بدء المكالمة الصوتية",
                startVideo = "بدء مكالمة الفيديو",
                endText = "إنهاء النص",
                endVoice = "إنهاء الصوت",
                endVideo = "إنهاء الفيديو",
                nextUser = "التالي",
                searchingPeer = "جارٍ البحث عن شريك متوافق...",
                onlineNow = "متصل الآن",
                ageGateTitle = "تأكيد العمر +18 مطلوب",
                ageGateConfirm = "تأكيد والدخول",
                typeMessageHint = "اكتب رسالة محترمة...",
                reportTitle = "إبلاغ",
                blockUser = "حظر",
                settingsTitle = "الإعدادات والخادم"
            )
            "es" -> AppCopy(
                heroTitle = "Conoce gente nueva en todo el mundo",
                heroSubtitle = "Chat aleatorio en tiempo real de texto, voz y video para adultos 18+.",
                textChat = "Texto",
                voiceChat = "Voz",
                videoChat = "Video",
                startText = "Iniciar Chat",
                startVoice = "Iniciar Llamada de Voz",
                startVideo = "Iniciar Videollamada",
                endText = "Finalizar Texto",
                endVoice = "Finalizar Voz",
                endVideo = "Finalizar Video",
                nextUser = "Siguiente",
                searchingPeer = "Buscando pareja compatible...",
                onlineNow = "en línea",
                ageGateTitle = "Verificación +18 requerida",
                ageGateConfirm = "Confirmar y Entrar",
                typeMessageHint = "Escribe un mensaje respetuoso...",
                reportTitle = "Reportar",
                blockUser = "Bloquear",
                settingsTitle = "Ajustes y Servidor"
            )
            else -> AppCopy(
                heroTitle = "Meet New People Around The World",
                heroSubtitle = "Instant anonymous text, HD voice, and real WebRTC video conversations for verified 18+ adults.",
                textChat = "Text Chat",
                voiceChat = "Voice Call",
                videoChat = "Video Call",
                startText = "Start Text Chat",
                startVoice = "Start Voice Call",
                startVideo = "Start Video Call",
                endText = "End Text",
                endVoice = "End Voice",
                endVideo = "End Video",
                nextUser = "Next",
                searchingPeer = "Finding a compatible partner...",
                onlineNow = "online now",
                ageGateTitle = "18+ Adult Eligibility Required",
                ageGateConfirm = "Confirm 18+ & Continue",
                typeMessageHint = "Write a respectful message...",
                reportTitle = "Report Partner",
                blockUser = "Block User",
                settingsTitle = "Settings & Server"
            )
        }
    }
}
