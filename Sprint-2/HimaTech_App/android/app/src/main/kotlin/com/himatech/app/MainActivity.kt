package com.himatech.app

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import com.himatech.keyboard.AlertStore
import com.himatech.keyboard.ChildSettings
import com.himatech.keyboard.ChildrenStore
import com.himatech.keyboard.LearnedWords
import com.himatech.keyboard.ParentAccount
import io.flutter.embedding.android.FlutterActivity
import io.flutter.embedding.engine.FlutterEngine
import io.flutter.plugin.common.EventChannel
import io.flutter.plugin.common.MethodChannel

/**
 * Bridge between the Flutter screens and the HimaTech keyboard that lives in this same app.
 *
 * Channel "himatech/keyboard" (Flutter calls, see lib/keyboard_bridge.dart):
 *   getStatus, openKeyboardSettings, showKeyboardPicker, openDialer {number},
 *   pairChild {childId, childName, age, parentPin}, checkParentPin {pin}, unpairChild,
 *   getChildren, addChild {name, age}, findChildByCode {code},
 *   removeChild {id} (deletes the child and its alerts; unpairs this phone if it was paired to that child),
 *   getAlerts (first deletes alerts whose child no longer exists on this phone), markAlertReviewed {id}, clearAlerts,
 *   createAccount {name, email, phone, password}, login {email, password},
 *   clearLearnedWords (the single words the keyboard learned on this phone for suggestions; also cleared on unpair/delete)
 * Channel "himatech/alerts" (stream): each new alert while the app is open.
 *
 * Nothing here carries text the child typed: alerts are the keyboard's text-free events.
 */
class MainActivity : FlutterActivity() {

    override fun configureFlutterEngine(flutterEngine: FlutterEngine) {
        super.configureFlutterEngine(flutterEngine)
        val messenger = flutterEngine.dartExecutor.binaryMessenger

        MethodChannel(messenger, "himatech/keyboard").setMethodCallHandler { call, result ->
            try {
                when (call.method) {
                    "getStatus" -> result.success(status())
                    "openKeyboardSettings" -> {
                        startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
                        result.success(null)
                    }
                    "openDialer" -> {
                        // ACTION_DIAL only fills the number; the child still presses call. No permission needed.
                        startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + (call.argument<String>("number") ?: ""))))
                        result.success(null)
                    }
                    "showKeyboardPicker" -> {
                        getSystemService(InputMethodManager::class.java).showInputMethodPicker()
                        result.success(null)
                    }
                    "pairChild" -> {
                        val age = call.argument<Int>("age") ?: ChildSettings.DEFAULT_AGE
                        ChildSettings.save(this, ChildSettings(
                            paired = true,
                            childId = call.argument<String>("childId") ?: "c_local",
                            childName = call.argument<String>("childName") ?: "",
                            age = age.coerceIn(5, 15),
                        ))
                        call.argument<String>("parentPin")?.takeIf { it.isNotEmpty() }
                            ?.let { ChildSettings.setParentPin(this, it) }
                        result.success(status())
                    }
                    "checkParentPin" -> result.success(ChildSettings.checkParentPin(this, call.argument<String>("pin") ?: ""))
                    "unpairChild" -> {
                        ChildSettings.clear(this)
                        LearnedWords.clear(this)
                        result.success(status())
                    }
                    "clearLearnedWords" -> {
                        LearnedWords.clear(this)
                        result.success(null)
                    }
                    "getChildren" -> result.success(ChildrenStore.all(this))
                    "addChild" -> result.success(ChildrenStore.add(this,
                        call.argument<String>("name") ?: "", call.argument<Int>("age") ?: ChildSettings.DEFAULT_AGE))
                    "removeChild" -> {
                        val id = call.argument<String>("id") ?: ""
                        if (id.isNotEmpty()) {
                            ChildrenStore.remove(this, id)
                            AlertStore.removeForChild(this, id)
                            LearnedWords.clear(this) // words the keyboard learned on this phone
                            val paired = ChildSettings.load(this)
                            if (paired.paired && paired.childId == id) ChildSettings.clear(this)
                        }
                        result.success(status())
                    }
                    "findChildByCode" -> result.success(ChildrenStore.findByCode(this, call.argument<String>("code") ?: ""))
                    "createAccount" -> {
                        ParentAccount.create(this, call.argument<String>("name") ?: "",
                            call.argument<String>("email") ?: "", call.argument<String>("phone") ?: "",
                            call.argument<String>("password") ?: "")
                        result.success(true)
                    }
                    "login" -> result.success(ParentAccount.login(this,
                        call.argument<String>("email") ?: "", call.argument<String>("password") ?: ""))
                    "getAlerts" -> {
                        // Drop alerts of children that no longer exist on this phone, then return the rest.
                        val keep = ChildrenStore.all(this).mapNotNull { it["id"] as? String }.toMutableSet()
                        val paired = ChildSettings.load(this)
                        if (paired.paired) keep.add(paired.childId)
                        AlertStore.removeOrphans(this, keep)
                        result.success(AlertStore.all(this))
                    }
                    "markAlertReviewed" -> {
                        call.argument<String>("id")?.let { AlertStore.markReviewed(this, it) }
                        result.success(null)
                    }
                    "clearAlerts" -> {
                        AlertStore.clear(this)
                        result.success(null)
                    }
                    else -> result.notImplemented()
                }
            } catch (e: Exception) {
                result.error("HIMATECH", e.javaClass.simpleName, null)
            }
        }

        EventChannel(messenger, "himatech/alerts").setStreamHandler(object : EventChannel.StreamHandler {
            override fun onListen(arguments: Any?, events: EventChannel.EventSink) {
                AlertStore.listener = { alert -> events.success(alert) }
            }

            override fun onCancel(arguments: Any?) {
                AlertStore.listener = null
            }
        })
    }

    override fun onDestroy() {
        AlertStore.listener = null
        super.onDestroy()
    }

    private fun status(): Map<String, Any> {
        val imm = getSystemService(InputMethodManager::class.java)
        val enabled = imm.enabledInputMethodList.any { it.packageName == packageName }
        val current = Settings.Secure.getString(contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD).orEmpty()
        val child = ChildSettings.load(this)
        return mapOf(
            "keyboardEnabled" to enabled,
            "keyboardSelected" to current.startsWith("$packageName/"),
            "paired" to child.paired,
            "childId" to child.childId,
            "childName" to child.childName,
            "age" to child.age,
            "ageBand" to child.ageBand,
        )
    }
}
