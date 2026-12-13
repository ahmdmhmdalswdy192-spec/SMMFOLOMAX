package com.maxcode.studio.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey val fullName: String,
    val name: String,
    val owner: String,
    val htmlUrl: String,
    val defaultBranch: String,
    val isPrivate: Boolean,
    val language: String?,
    val topics: List<String>
)
