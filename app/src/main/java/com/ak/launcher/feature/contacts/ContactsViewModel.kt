package com.ak.launcher.feature.contacts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ak.launcher.core.permissions.OptionalAccessStatus
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface ContactEditorState {
    data object Closed : ContactEditorState
    data object Add : ContactEditorState
    data class Edit(val contact: ContactEntry) : ContactEditorState
}

sealed interface PendingWriteAction {
    data object OpenAdd : PendingWriteAction
    data class OpenEdit(val contact: ContactEntry) : PendingWriteAction
    data class ToggleFavorite(val contact: ContactEntry) : PendingWriteAction
    data class ConfirmDelete(val contact: ContactEntry) : PendingWriteAction
}

sealed interface ContactsEvent {
    data object RequestReadPermission : ContactsEvent
    data object RequestWritePermission : ContactsEvent
}

data class ContactsUiState(
    val accessStatus: OptionalAccessStatus = OptionalAccessStatus.NOT_REQUESTED,
    val searchQuery: String = "",
    val favoritesOnly: Boolean = false,
    val contacts: List<ContactEntry> = emptyList(),
    val favoriteContacts: List<ContactEntry> = emptyList(),
    val selectedContact: ContactEntry? = null,
    val editorState: ContactEditorState = ContactEditorState.Closed,
    val pendingDeleteContact: ContactEntry? = null,
    val statusNotice: String? = null,
)

@HiltViewModel
class ContactsViewModel @Inject constructor(
    private val repository: ContactsRepository,
) : ViewModel() {

    private val _events = Channel<ContactsEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    private val accessStatus = MutableStateFlow(
        if (repository.hasReadPermission()) OptionalAccessStatus.GRANTED else OptionalAccessStatus.NOT_REQUESTED,
    )
    private val allContacts = MutableStateFlow<List<ContactEntry>>(emptyList())
    private val searchQuery = MutableStateFlow("")
    private val favoritesOnly = MutableStateFlow(false)
    private val selectedContactId = MutableStateFlow<Long?>(null)
    private val editorState = MutableStateFlow<ContactEditorState>(ContactEditorState.Closed)
    private val pendingDelete = MutableStateFlow<ContactEntry?>(null)
    private val statusNotice = MutableStateFlow<String?>(null)

    private var pendingWriteAction: PendingWriteAction? = null

    init {
        if (repository.hasReadPermission()) {
            reloadContacts()
        }
    }

    private data class ModalBundle(
        val selectedId: Long?,
        val editor: ContactEditorState,
        val deleteTarget: ContactEntry?,
        val notice: String?,
    )

    private val modalFlow = combine(
        selectedContactId,
        editorState,
        pendingDelete,
        statusNotice,
    ) { selId, ed, del, notice ->
        ModalBundle(selId, ed, del, notice)
    }

    val uiState: StateFlow<ContactsUiState> = combine(
        accessStatus,
        allContacts,
        searchQuery,
        favoritesOnly,
        modalFlow,
    ) { status, list, query, favOnly, modal ->
        val favorites = list.filter { it.isFavorite }
        val base = if (favOnly) favorites else list
        val clean = query.trim()
        val filtered = if (clean.isEmpty()) {
            base
        } else {
            base.filter { c ->
                c.displayName.contains(clean, ignoreCase = true) ||
                    c.phoneNumbers.any { it.contains(clean, ignoreCase = true) } ||
                    c.emails.any { it.contains(clean, ignoreCase = true) }
            }
        }

        ContactsUiState(
            accessStatus = status,
            searchQuery = query,
            favoritesOnly = favOnly,
            contacts = filtered,
            favoriteContacts = favorites,
            selectedContact = list.firstOrNull { it.id == modal.selectedId },
            editorState = modal.editor,
            pendingDeleteContact = modal.deleteTarget,
            statusNotice = modal.notice,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ContactsUiState(),
    )

    fun refreshOnResume() {
        if (repository.hasReadPermission()) {
            accessStatus.value = OptionalAccessStatus.GRANTED
            reloadContacts()
        }
    }

    fun requestReadAccess() {
        statusNotice.value = null
        _events.trySend(ContactsEvent.RequestReadPermission)
    }

    fun onReadPermissionResult(granted: Boolean) {
        if (granted) {
            accessStatus.value = OptionalAccessStatus.GRANTED
            statusNotice.value = null
            reloadContacts()
        } else {
            accessStatus.value = OptionalAccessStatus.DENIED_FALLBACK
            statusNotice.value = "Contacts access declined. Direct dial/SMS fallback remains active."
        }
    }

    fun onWritePermissionResult(granted: Boolean) {
        val action = pendingWriteAction
        pendingWriteAction = null
        if (!granted) {
            statusNotice.value = "Write contacts permission declined. Directory stays read-only."
            return
        }
        statusNotice.value = null
        when (action) {
            PendingWriteAction.OpenAdd -> editorState.value = ContactEditorState.Add
            is PendingWriteAction.OpenEdit -> editorState.value = ContactEditorState.Edit(action.contact)
            is PendingWriteAction.ToggleFavorite -> executeToggleFavorite(action.contact)
            is PendingWriteAction.ConfirmDelete -> pendingDelete.value = action.contact
            null -> Unit
        }
    }

    fun onSearchQueryChange(query: String) {
        searchQuery.value = query
    }

    fun setFavoritesOnly(enabled: Boolean) {
        favoritesOnly.value = enabled
    }

    fun openDetails(contact: ContactEntry) {
        selectedContactId.value = contact.id
    }

    fun closeDetails() {
        selectedContactId.value = null
    }

    fun beginAddContact() {
        if (repository.hasWritePermission()) {
            editorState.value = ContactEditorState.Add
        } else {
            pendingWriteAction = PendingWriteAction.OpenAdd
            _events.trySend(ContactsEvent.RequestWritePermission)
        }
    }

    fun beginEditContact(contact: ContactEntry) {
        if (repository.hasWritePermission()) {
            editorState.value = ContactEditorState.Edit(contact)
        } else {
            pendingWriteAction = PendingWriteAction.OpenEdit(contact)
            _events.trySend(ContactsEvent.RequestWritePermission)
        }
    }

    fun closeEditor() {
        editorState.value = ContactEditorState.Closed
    }

    fun saveContact(name: String, phone: String, email: String) {
        val currentEditor = editorState.value
        if (name.isBlank()) {
            statusNotice.value = "Contact name is required."
            return
        }
        editorState.value = ContactEditorState.Closed
        viewModelScope.launch {
            val ok = when (currentEditor) {
                ContactEditorState.Add -> repository.addContact(name, phone, email)
                is ContactEditorState.Edit -> repository.updateContact(
                    contactId = currentEditor.contact.id,
                    newName = name,
                    newPhone = phone,
                    newEmail = email,
                )
                ContactEditorState.Closed -> false
            }
            if (ok) {
                statusNotice.value = null
                reloadContacts()
            } else {
                statusNotice.value = "Unable to save contact."
            }
        }
    }

    fun requestToggleFavorite(contact: ContactEntry) {
        if (repository.hasWritePermission()) {
            executeToggleFavorite(contact)
        } else {
            pendingWriteAction = PendingWriteAction.ToggleFavorite(contact)
            _events.trySend(ContactsEvent.RequestWritePermission)
        }
    }

    private fun executeToggleFavorite(contact: ContactEntry) {
        viewModelScope.launch {
            if (repository.toggleFavorite(contact)) {
                reloadContacts()
            }
        }
    }

    fun requestDeleteWithConfirmation(contact: ContactEntry) {
        if (repository.hasWritePermission()) {
            pendingDelete.value = contact
        } else {
            pendingWriteAction = PendingWriteAction.ConfirmDelete(contact)
            _events.trySend(ContactsEvent.RequestWritePermission)
        }
    }

    fun cancelDelete() {
        pendingDelete.value = null
    }

    fun confirmDelete() {
        val target = pendingDelete.value ?: return
        pendingDelete.value = null
        selectedContactId.value = null
        viewModelScope.launch {
            if (repository.deleteContact(target)) {
                reloadContacts()
            } else {
                statusNotice.value = "Unable to delete contact."
            }
        }
    }

    fun dial(number: String) {
        repository.openDialer(number)
    }

    fun message(number: String) {
        repository.openSmsApp(number)
    }

    fun availableLetters(contacts: List<ContactEntry>): Set<String> {
        return contacts.mapNotNull { c ->
            val ch = c.displayName.firstOrNull()?.uppercaseChar() ?: return@mapNotNull null
            if (ch in 'A'..'Z') ch.toString() else "#"
        }.toSet()
    }

    fun indexForLetter(letter: String, contacts: List<ContactEntry>): Int {
        if (letter.isEmpty() || contacts.isEmpty()) return -1
        if (letter == "#") {
            return contacts.indexOfFirst { c ->
                val first = c.displayName.firstOrNull() ?: return@indexOfFirst false
                !first.isLetter()
            }.coerceAtLeast(0)
        }
        val target = letter.first().uppercaseChar()
        return contacts.indexOfFirst { c ->
            c.displayName.firstOrNull()?.uppercaseChar() == target
        }
    }

    private fun reloadContacts() {
        viewModelScope.launch {
            allContacts.value = repository.loadContacts()
        }
    }
}
