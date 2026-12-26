package com.example.linkpad

import android.app.Application
import com.example.linkpad.data.LinkNoteRepository
import com.example.linkpad.data.local.LinkPadDatabase
import com.example.linkpad.data.metadata.MetadataFetcher

class LinkPadApplication : Application() {

    val database: LinkPadDatabase by lazy {
        LinkPadDatabase.getInstance(this)
    }

    val metadataFetcher: MetadataFetcher by lazy {
        MetadataFetcher()
    }

    val repository: LinkNoteRepository by lazy {
        LinkNoteRepository(
            dao = database.linkNoteDao(),
            metadataFetcher = metadataFetcher
        )
    }
}
