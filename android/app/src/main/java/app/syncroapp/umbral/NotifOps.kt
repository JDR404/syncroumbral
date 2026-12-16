package app.syncroapp.umbral

import android.app.Notification
import android.app.NotificationManager
import android.app.RemoteInput
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import org.json.JSONArray
import org.json.JSONObject

/** Notificaciones para el PC: serialización y acciones (responder, pulsar un botón, descartar). */
object NotifOps {
    private const val MAX_TEXT = 2000

    fun handle(ctx: Context, op: String, a: JSONObject): JSONObject = when (op) {
        "notifs" -> list(ctx)
        "notif_reply" -> act(ctx, a.getString("key"), a.getInt("index"), a.getString("text"))
        "notif_action" -> act(ctx, a.getString("key"), a.getInt("index"), null)
        "notif_dismiss" -> dismiss(ctx, a.getString("key"))
        "notif_clear_all" -> clearAll(ctx)
        else -> throw IllegalArgumentException("Operación desconocida: $op")
    }

    private fun isCall(ctx: Context, sbn: StatusBarNotification): Boolean {
        val n = sbn.notification
        return n.category == Notification.CATEGORY_CALL ||
            (CallOps.isCellularPkg(ctx, sbn.packageName) && n.flags and Notification.FLAG_FOREGROUND_SERVICE != 0 &&
                !n.actions.isNullOrEmpty())
    }

    /** Null si no debe mostrarse (en curso, resumen de grupo o sin contenido). */
    fun toJson(ctx: Context, sbn: StatusBarNotification, ranking: NotificationListenerService.RankingMap?): JSONObject? {
        val n = sbn.notification
        // Lo primero: una app excluida no se llega a leer.
        val prefs = NotifPrefs(ctx)
        prefs.addSeen(sbn.packageName)
        val rules = prefs.rules()
        if (NotifPolicy.appLevel(rules, sbn.packageName) == NotifPolicy.Level.NONE) return null
        // Las llamadas se muestran siempre (aunque Android las marque "en curso"): el PC debe poder contestarlas o rechazarlas.
        // La app de teléfono del sistema a veces cambia la categoría al actualizar la notificación de la llamada: se reconoce
        // también por ser un servicio en primer plano de esa app.
        val isCall = isCall(ctx, sbn)
        val isMedia = !isCall && (n.category == Notification.CATEGORY_TRANSPORT ||
            n.extras.getString(Notification.EXTRA_TEMPLATE).orEmpty().contains("MediaStyle"))
        val ongoing = Notification.FLAG_ONGOING_EVENT or Notification.FLAG_FOREGROUND_SERVICE
        if (!isCall && !isMedia && (n.flags and ongoing != 0 || n.flags and Notification.FLAG_GROUP_SUMMARY != 0)) return null

        val e = n.extras
        val title = e.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = (e.getCharSequence(Notification.EXTRA_BIG_TEXT) ?: e.getCharSequence(Notification.EXTRA_TEXT))
            ?.toString().orEmpty().take(MAX_TEXT)
        if (title.isEmpty() && text.isEmpty()) return null

        val sub = e.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString().orEmpty()
        val level = if (isCall) NotifPolicy.appLevel(rules, sbn.packageName)
        else NotifPolicy.level(rules, sbn.packageName, n.visibility == Notification.VISIBILITY_SECRET, title, text, sub)
        if (level == NotifPolicy.Level.NONE) return null
        val full = level == NotifPolicy.Level.FULL

        var quiet = false
        if (ranking != null) {
            val r = NotificationListenerService.Ranking()
            if (ranking.getRanking(sbn.key, r)) quiet = r.importance < NotificationManager.IMPORTANCE_DEFAULT
        }

        val actions = JSONArray()
        // Los botones pueden llevar contenido («Copiar 123456») y responder exige ver el mensaje: solo con contenido completo.
        if (full) n.actions?.forEachIndexed { i, act ->
            val ri = act.remoteInputs
            actions.put(
                JSONObject().put("index", i).put("title", act.title?.toString().orEmpty())
                    .put("reply", !ri.isNullOrEmpty())
                    .put("hint", ri?.firstOrNull()?.label?.toString().orEmpty())
            )
        }

        val pm = ctx.packageManager
        val app = try { pm.getApplicationLabel(pm.getApplicationInfo(sbn.packageName, 0)).toString() } catch (_: Exception) { sbn.packageName }
        val out = JSONObject()
            .put("key", NotifPolicy.publicKey(sbn.key, level)).put("pkg", sbn.packageName).put("app", app)
            .put("title", if (full) title else app)
            .put("text", if (full) text else if (isCall) "Llamada" else "Contenido oculto en el móvil")
            .put("sub", if (full) sub else "")
            .put("when", sbn.postTime).put("actions", actions)
            .put("quiet", quiet && !isCall).put("clearable", sbn.isClearable)
            .put("call", isCall)
            // Android 12 o superior indica si la llamada es entrante (1) o ya está en curso (2).
            .put(
                "incoming",
                isCall && (
                    (android.os.Build.VERSION.SDK_INT >= 31 &&
                        e.getInt(Notification.EXTRA_CALL_TYPE, -1) == Notification.CallStyle.CALL_TYPE_INCOMING) ||
                        // Apps que no usan CallStyle: si tiene botón "Contestar", todavía está sonando.
                        CallOps.hasAnswerAction(n)
                    )
            )
            .put("media", isMedia)
        if (isMedia && full) artwork(ctx, n)?.let { out.put("art", it) }
        return out
    }

    /** Carátula de la canción: miniatura JPEG de 96 px en base64 (unos pocos KB). Null si la notificación no trae imagen. */
    private fun artwork(ctx: Context, n: Notification): String? = try {
        val e = n.extras
        val bmp: android.graphics.Bitmap? = (e.getParcelable<android.graphics.Bitmap>(Notification.EXTRA_PICTURE)
            ?: n.getLargeIcon()?.loadDrawable(ctx)?.let { d ->
                val w = d.intrinsicWidth.coerceAtLeast(1)
                val h = d.intrinsicHeight.coerceAtLeast(1)
                android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888).also {
                    val c = android.graphics.Canvas(it)
                    d.setBounds(0, 0, w, h)
                    d.draw(c)
                }
            })
        bmp?.let {
            val s = android.graphics.Bitmap.createScaledBitmap(it, 96, 96, true)
            val bo = java.io.ByteArrayOutputStream()
            s.compress(android.graphics.Bitmap.CompressFormat.JPEG, 75, bo)
            android.util.Base64.encodeToString(bo.toByteArray(), android.util.Base64.NO_WRAP)
        }
    } catch (_: Exception) { null }

    private fun list(ctx: Context): JSONObject {
        val svc = NotifService.instance ?: return JSONObject().put("granted", false).put("items", JSONArray())
        val items = JSONArray()
        val ranking = svc.currentRanking
        for (sbn in svc.activeNotifications.orEmpty()) toJson(ctx, sbn, ranking)?.let { items.put(it) }
        return JSONObject().put("granted", true).put("items", items)
    }

    /** Cómo se comparte ahora esta notificación (null si no se comparte). Se recalcula siempre: manda lo último elegido. */
    fun sharedAs(ctx: Context, sbn: StatusBarNotification): Pair<String, NotifPolicy.Level>? {
        val n = sbn.notification
        val rules = NotifPrefs(ctx).rules()
        val e = n.extras
        val level = if (isCall(ctx, sbn)) NotifPolicy.appLevel(rules, sbn.packageName)
        else NotifPolicy.level(
            rules, sbn.packageName, n.visibility == Notification.VISIBILITY_SECRET,
            e.getCharSequence(Notification.EXTRA_TITLE),
            e.getCharSequence(Notification.EXTRA_BIG_TEXT) ?: e.getCharSequence(Notification.EXTRA_TEXT),
            e.getCharSequence(Notification.EXTRA_SUB_TEXT),
        )
        return if (level == NotifPolicy.Level.NONE) null else NotifPolicy.publicKey(sbn.key, level) to level
    }

    private fun find(ctx: Context, key: String): Triple<NotifService, StatusBarNotification, NotifPolicy.Level> {
        val svc = NotifService.instance ?: throw IllegalStateException("Falta el acceso a las notificaciones en el móvil")
        for (sbn in svc.activeNotifications.orEmpty()) {
            val (k, level) = sharedAs(ctx, sbn) ?: continue
            if (k == key) return Triple(svc, sbn, level)
        }
        throw IllegalStateException("La notificación ya no existe o no se comparte")
    }

    /** Pulsa una acción de la notificación. Con `text` rellena el campo de respuesta (RemoteInput). */
    private fun act(ctx: Context, key: String, index: Int, text: String?): JSONObject {
        val (_, sbn, level) = find(ctx, key)
        check(level == NotifPolicy.Level.FULL) { "El móvil no comparte el contenido de esta notificación" }
        val action = sbn.notification.actions?.getOrNull(index) ?: throw IllegalStateException("Acción no encontrada")
        val intent = Intent()
        if (text != null) {
            val inputs = action.remoteInputs ?: throw IllegalStateException("Esta acción no admite respuesta")
            val results = Bundle()
            for (r in inputs) results.putCharSequence(r.resultKey, text)
            RemoteInput.addResultsToIntent(inputs, intent, results)
        }
        action.actionIntent.send(ctx, 0, intent)
        return JSONObject()
    }

    /** Descarta todas las notificaciones que se pueden descartar (no toca las de música, llamadas en curso, etc.). */
    private fun clearAll(ctx: Context): JSONObject {
        val svc = NotifService.instance ?: throw IllegalStateException("Falta el acceso a las notificaciones en el móvil")
        val keys = svc.activeNotifications.orEmpty().filter { it.isClearable && sharedAs(ctx, it) != null }.map { it.key }
        if (keys.isNotEmpty()) svc.cancelNotifications(keys.toTypedArray())
        return JSONObject().put("n", keys.size)
    }

    private fun dismiss(ctx: Context, key: String): JSONObject {
        val (svc, sbn) = find(ctx, key)
        if (!sbn.isClearable) throw IllegalStateException("Esta notificación no se puede descartar")
        svc.cancelNotification(sbn.key)
        return JSONObject()
    }
}
