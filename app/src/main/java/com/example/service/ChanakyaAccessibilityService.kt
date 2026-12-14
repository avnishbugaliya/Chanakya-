package com.example.service

import android.accessibilityservice.AccessibilityService
import android.os.Bundle
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.example.core.security.KeystoreCryptoManager
import com.example.data.ChanakyaDatabase
import com.example.data.MemoryRepository
import com.example.data.PreferencesRepository
import com.example.focus.DistractionClassifier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class ActiveScreenContext(
    val packageName: String = "",
    val lastShieldNotice: String = ""
)

class ChanakyaAccessibilityService : AccessibilityService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var reelsShieldEnabled = true
    private var adultFilterEnabled = true
    private var lastBlockTimestamp = 0L

    private lateinit var memoryRepo: MemoryRepository

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        val dao = ChanakyaDatabase.getInstance(applicationContext).chanakyaDao()
        memoryRepo = MemoryRepository(dao, KeystoreCryptoManager())
        val prefs = PreferencesRepository(applicationContext)
        serviceScope.launch {
            prefs.settingsFlow.collect { s ->
                reelsShieldEnabled = s.reelsShortsShieldEnabled
                adultFilterEnabled = s.adultFilterEnabled
            }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val evt = event ?: return
        val pkg = evt.packageName?.toString().orEmpty()
        if (pkg.isBlank()) return

        _screenContext.value = _screenContext.value.copy(packageName = pkg)

        if (!reelsShieldEnabled && !adultFilterEnabled) return

        val root = rootInActiveWindow ?: return
        val (texts, viewIds) = sampleShallowNodes(root, maxNodes = 36)

        val verdict = DistractionClassifier.evaluateScreen(
            packageName = pkg,
            visibleTextSamples = texts,
            viewIds = viewIds,
            reelsShortsShieldEnabled = reelsShieldEnabled,
            adultFilterEnabled = adultFilterEnabled
        )

        if (verdict.isBlocked) {
            val now = System.currentTimeMillis()
            if (now - lastBlockTimestamp >= 2500L) {
                lastBlockTimestamp = now
                if (verdict.shouldNavigateBack) {
                    performGlobalAction(GLOBAL_ACTION_BACK)
                }
                _screenContext.value = _screenContext.value.copy(lastShieldNotice = verdict.reason)
                serviceScope.launch {
                    memoryRepo.logDistraction(
                        category = verdict.category.name,
                        packageName = pkg,
                        reason = verdict.reason,
                        actionTaken = "GLOBAL_ACTION_BACK"
                    )
                }
            }
        }
    }

    override fun onInterrupt() {}

    override fun onDestroy() {
        super.onDestroy()
        if (instance === this) instance = null
        serviceScope.cancel()
    }

    fun captureVisibleScreenSummary(): String {
        val root = rootInActiveWindow ?: return ""
        val (texts, _) = sampleShallowNodes(root, maxNodes = 48)
        return texts.distinct().take(16).joinToString(" • ")
    }

    fun performGlobalBack(): Boolean = performGlobalAction(GLOBAL_ACTION_BACK)

    fun performScroll(forward: Boolean): Boolean {
        val root = rootInActiveWindow ?: return false
        val scrollable = findScrollableNode(root) ?: return false
        val action = if (forward) AccessibilityNodeInfo.ACTION_SCROLL_FORWARD else AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
        return scrollable.performAction(action)
    }

    fun clickNodeByText(targetText: String): Boolean {
        if (targetText.isBlank()) return false
        val root = rootInActiveWindow ?: return false
        val matches = root.findAccessibilityNodeInfosByText(targetText).orEmpty()
        for (node in matches) {
            var current: AccessibilityNodeInfo? = node
            while (current != null) {
                if (current.isClickable) {
                    return current.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                }
                current = current.parent
            }
        }
        return false
    }

    fun typeIntoFocusedField(text: String): Boolean {
        val root = rootInActiveWindow ?: return false
        val focused = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT) ?: return false
        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        }
        return focused.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
    }

    private fun findScrollableNode(root: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        var visited = 0
        while (queue.isNotEmpty() && visited < 40) {
            val node = queue.removeFirst()
            visited++
            if (node.isScrollable) return node
            for (i in 0 until node.childCount) {
                node.getChild(i)?.let { queue.add(it) }
            }
        }
        return null
    }

    private fun sampleShallowNodes(root: AccessibilityNodeInfo, maxNodes: Int): Pair<List<String>, List<String>> {
        val texts = mutableListOf<String>()
        val ids = mutableListOf<String>()
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        var visited = 0

        while (queue.isNotEmpty() && visited < maxNodes) {
            val node = queue.removeFirst()
            visited++
            node.text?.toString()?.trim()?.takeIf { it.isNotBlank() }?.let { texts.add(it) }
            node.contentDescription?.toString()?.trim()?.takeIf { it.isNotBlank() }?.let { texts.add(it) }
            node.viewIdResourceName?.trim()?.takeIf { it.isNotBlank() }?.let { ids.add(it) }

            for (i in 0 until node.childCount) {
                node.getChild(i)?.let { queue.add(it) }
            }
        }
        return texts to ids
    }

    companion object {
        @Volatile
        var instance: ChanakyaAccessibilityService? = null
            private set

        private val _screenContext = MutableStateFlow(ActiveScreenContext())
        val screenContext: StateFlow<ActiveScreenContext> = _screenContext.asStateFlow()

        fun isServiceEnabled(): Boolean = instance != null
    }
}
