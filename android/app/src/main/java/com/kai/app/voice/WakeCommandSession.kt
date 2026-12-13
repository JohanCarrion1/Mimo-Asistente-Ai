package com.kai.app.voice

/** A partial result can open the panel, but only a confirmed transcript can send a command. */
internal class WakeCommandSession {
    sealed interface Update {
        data class Preview(val text: String) : Update
        data class Send(val text: String) : Update
        data object AwaitCommand : Update
        data object Dismiss : Update
    }

    var awaitingCommand = false
        private set
    private var previewing = false

    fun transcript(text: String, final: Boolean): Update? {
        val phrase = WakePhrase.parse(text)
        val command = if (phrase.detected) phrase.command.trim() else text.trim()
        if (!final) {
            if (!phrase.detected && !awaitingCommand) return null
            previewing = true
            return Update.Preview(command)
        }
        if (phrase.detected) {
            if (command.isEmpty()) {
                awaitingCommand = true
                previewing = false
                return Update.AwaitCommand
            }
        } else if (!awaitingCommand || command.isEmpty()) {
            return utteranceFailed()
        }
        reset()
        return Update.Send(command)
    }

    fun utteranceFailed(): Update? {
        if (!previewing) return null
        previewing = false
        return if (awaitingCommand) Update.AwaitCommand else Update.Dismiss
    }

    fun reset() {
        awaitingCommand = false
        previewing = false
    }
}
