package es.ulpgc.pamn.carteleracine.notifications

/** Texto del aviso; se separa del receptor para probarlo sin Android. */
fun sessionReminderText(movieTitle: String): String =
    "Tienes una entrada para «$movieTitle», que empieza en una hora."
