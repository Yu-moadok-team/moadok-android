package com.moadok.ui.party

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moadok.data.repository.PartyRepository
import kotlinx.coroutines.launch

class PartyListViewModel(private val repo: PartyRepository) : ViewModel() {
    val parties = repo.parties

    fun delete(id: String) {
        viewModelScope.launch { repo.delete(id) }
    }
}