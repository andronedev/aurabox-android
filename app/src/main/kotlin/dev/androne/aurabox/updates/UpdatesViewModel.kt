package dev.androne.aurabox.updates

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val DAY = 86_400_000L

/** The last versions published, as far as this phone knows. */
data class Updates(
    val isAutomatic: Boolean = true,
    val firmware: Release? = null,
    val application: Release? = null,
    val check: Check = Check.NONE,
) {
    /** Where the check the user asked for is. One made alone says nothing. */
    enum class Check { NONE, RUNNING, DONE, NO_ANSWER }
}

/** Looks for new versions, once a day at most unless asked. */
class UpdatesViewModel(
    private val source: ReleaseSource,
    private val memory: UpdatesMemory,
    private val now: () -> Long,
) : ViewModel() {
    private val mutableState =
        MutableStateFlow(Updates(memory.isAutomatic, memory[Project.FIRMWARE], memory[Project.APPLICATION]))
    val state: StateFlow<Updates> = mutableState.asStateFlow()

    fun setAutomatic(isAutomatic: Boolean) {
        memory.isAutomatic = isAutomatic
        mutableState.update { it.copy(isAutomatic = isAutomatic) }
        checkDaily()
    }

    /** A try without an answer counts too: the next one is tomorrow. */
    fun checkDaily() {
        if (memory.isAutomatic && now() - memory.lastCheck !in 0 until DAY) viewModelScope.launch { look() }
    }

    fun check() {
        if (state.value.check == Updates.Check.RUNNING) return
        mutableState.update { it.copy(check = Updates.Check.RUNNING) }
        viewModelScope.launch {
            val isAnswered = look()
            mutableState.update { it.copy(check = if (isAnswered) Updates.Check.DONE else Updates.Check.NO_ANSWER) }
        }
    }

    /** False unless every project answered. What was known stays. */
    private suspend fun look(): Boolean {
        memory.lastCheck = now()
        val releases =
            Project.entries
                .map { viewModelScope.async { source.read(it)?.let(Release::readAll) } }
                .awaitAll()
        for ((project, all) in Project.entries zip releases) {
            all?.maxByOrNull { it.version }?.let { memory[project] = it }
        }
        mutableState.update {
            it.copy(firmware = memory[Project.FIRMWARE], application = memory[Project.APPLICATION])
        }
        return releases.none { it == null }
    }
}
