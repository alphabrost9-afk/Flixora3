package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.CategoryItem
import com.example.data.ContentCategories
import com.example.data.MediaContent
import com.example.data.UserProfile
import com.example.ui.components.FlixoraGradientButton
import com.example.ui.theme.FlixoraBorder
import com.example.ui.theme.FlixoraCyanLight
import com.example.ui.theme.FlixoraError
import com.example.ui.theme.FlixoraPurple
import com.example.ui.theme.FlixoraSurface
import com.example.ui.theme.FlixoraSurfaceElevated
import com.example.ui.theme.FlixoraTextMuted
import com.example.ui.theme.FlixoraTextPrimary
import com.example.ui.theme.FlixoraTextSecondary
import com.example.viewmodel.FlixoraViewModel

@Composable
fun AdminCategoriesTab(
    categories: List<CategoryItem>,
    contentList: List<MediaContent>,
    actorProfile: UserProfile,
    viewModel: FlixoraViewModel
) {
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val effectiveCategories = remember(categories) {
        if (categories.isNotEmpty()) {
            categories
        } else {
            ContentCategories.ALL.mapIndexed { idx, name ->
                CategoryItem(categoryId = "", name = name, sortOrder = idx.toLong())
            }
        }
    }

    var showAddDialog by remember { mutableStateOf(false) }
    var editingCategory by remember { mutableStateOf<CategoryItem?>(null) }
    var pendingDelete by remember { mutableStateOf<CategoryItem?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Categories (${effectiveCategories.size})",
                    style = MaterialTheme.typography.titleLarge,
                    color = FlixoraTextPrimary
                )
                Text(
                    text = "Add, rename, or delete catalog categories.",
                    style = MaterialTheme.typography.labelSmall,
                    color = FlixoraTextMuted
                )
            }
            FlixoraGradientButton(
                text = "Add",
                icon = Icons.Rounded.Add,
                onClick = { showAddDialog = true },
                modifier = Modifier.height(48.dp),
                testTag = "admin_add_category_button"
            )
        }

        Surface(
            color = FlixoraSurfaceElevated,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp)
                .border(1.dp, FlixoraBorder, RoundedCornerShape(12.dp))
        ) {
            Text(
                text = "Changes update Home, Category, Search, and Upload screens live. Renaming updates linked titles automatically.",
                style = MaterialTheme.typography.labelSmall,
                color = FlixoraTextSecondary,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
            )
        }

        LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(
                items = effectiveCategories,
                key = { it.categoryId.ifBlank { "default_${it.name}" } }
            ) { cat ->
                val linkedCount = remember(contentList, cat.name) {
                    contentList.count { it.category.equals(cat.name, ignoreCase = true) }
                }
                val slug = remember(cat.name) {
                    cat.name.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_')
                }
                val isBuiltIn = remember(cat.name) {
                    ContentCategories.ALL.any { it.equals(cat.name, ignoreCase = true) }
                }
                val canDelete = effectiveCategories.size > 1

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(FlixoraSurface)
                        .border(1.dp, FlixoraBorder, RoundedCornerShape(16.dp))
                        .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(FlixoraPurple.copy(alpha = 0.22f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Category,
                            contentDescription = null,
                            tint = FlixoraCyanLight,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = cat.name,
                            style = MaterialTheme.typography.titleSmall,
                            color = FlixoraTextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = when (linkedCount) {
                                    0 -> "No titles yet"
                                    1 -> "1 title"
                                    else -> "$linkedCount titles"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (linkedCount > 0) FlixoraCyanLight else FlixoraTextMuted
                            )
                            if (!isBuiltIn) {
                                Surface(
                                    color = FlixoraPurple.copy(alpha = 0.22f),
                                    shape = RoundedCornerShape(999.dp)
                                ) {
                                    Text(
                                        text = "Custom",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = FlixoraCyanLight,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }
                    IconButton(
                        onClick = { editingCategory = cat },
                        modifier = Modifier.testTag("edit_category_$slug")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "Edit ${cat.name}",
                            tint = FlixoraCyanLight
                        )
                    }
                    IconButton(
                        onClick = { pendingDelete = cat },
                        enabled = canDelete && !isBusy,
                        modifier = Modifier.testTag("delete_category_$slug")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Delete,
                            contentDescription = "Delete ${cat.name}",
                            tint = if (canDelete) FlixoraError else FlixoraTextMuted.copy(alpha = 0.4f)
                        )
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        CategoryEditDialog(
            title = "Add Category",
            initialName = "",
            helperText = "Example: Punjabi, Horror, Documentary, K-Drama",
            existingNames = effectiveCategories.map { it.name },
            isBusy = isBusy,
            confirmLabel = "Add",
            onDismiss = { showAddDialog = false },
            onSave = { newName ->
                viewModel.addCategory(newName, actorProfile) {
                    showAddDialog = false
                }
            }
        )
    }

    editingCategory?.let { cat ->
        CategoryEditDialog(
            title = "Edit Category",
            initialName = cat.name,
            helperText = "Renaming updates all titles currently in \"${cat.name}\".",
            existingNames = effectiveCategories.filter { !it.name.equals(cat.name, ignoreCase = true) }.map { it.name },
            isBusy = isBusy,
            confirmLabel = "Save",
            onDismiss = { editingCategory = null },
            onSave = { newName ->
                if (newName.equals(cat.name, ignoreCase = false)) {
                    editingCategory = null
                } else {
                    viewModel.renameCategory(cat, newName, actorProfile) {
                        editingCategory = null
                    }
                }
            }
        )
    }

    pendingDelete?.let { cat ->
        val linkedCount = contentList.count { it.category.equals(cat.name, ignoreCase = true) }
        val remaining = effectiveCategories.map { it.name }.filter { !it.equals(cat.name, ignoreCase = true) }
        val fallbackTarget = remaining.firstOrNull { it.equals(ContentCategories.OTHER_CONTENT, ignoreCase = true) }
            ?: remaining.firstOrNull()
            ?: ContentCategories.OTHER_CONTENT

        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = FlixoraSurface,
            title = { Text("Delete \"${cat.name}\"?", color = FlixoraTextPrimary) },
            text = {
                Text(
                    text = if (linkedCount > 0) {
                        "$linkedCount title${if (linkedCount == 1) "" else "s"} in \"${cat.name}\" will be moved to \"$fallbackTarget\"."
                    } else {
                        "This removes \"${cat.name}\" from Home, Search, and Upload menus."
                    },
                    color = FlixoraTextSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteCategory(cat, actorProfile) {
                            pendingDelete = null
                        }
                    },
                    enabled = !isBusy,
                    modifier = Modifier.testTag("confirm_delete_category_button")
                ) {
                    Text("Delete", color = FlixoraError, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text("Cancel", color = FlixoraTextSecondary)
                }
            }
        )
    }
}

@Composable
private fun CategoryEditDialog(
    title: String,
    initialName: String,
    helperText: String,
    existingNames: List<String>,
    isBusy: Boolean,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var value by remember(initialName) { mutableStateOf(initialName) }
    val trimmed = value.trim()
    val errorText = when {
        value.isNotEmpty() && trimmed.isBlank() -> "Category name cannot be empty."
        trimmed.length > 50 -> "Maximum 50 characters allowed."
        trimmed.isNotBlank() && existingNames.any { it.equals(trimmed, ignoreCase = true) } ->
            "\"$trimmed\" already exists."
        else -> null
    }
    val canSave = trimmed.isNotBlank() && errorText == null && !isBusy

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = FlixoraSurface,
        title = { Text(title, style = MaterialTheme.typography.headlineSmall, color = FlixoraTextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(helperText, style = MaterialTheme.typography.bodySmall, color = FlixoraTextSecondary)
                OutlinedTextField(
                    value = value,
                    onValueChange = { if (it.length <= 50) value = it },
                    label = { Text("Category Name") },
                    placeholder = { Text("e.g. Punjabi") },
                    singleLine = true,
                    isError = errorText != null,
                    supportingText = {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = errorText.orEmpty(),
                                color = if (errorText != null) FlixoraError else FlixoraTextMuted
                            )
                            Text("${trimmed.length}/50", color = FlixoraTextMuted)
                        }
                    },
                    colors = adminFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("category_name_input")
                )
                Spacer(Modifier.height(2.dp))
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(trimmed) },
                enabled = canSave,
                modifier = Modifier.testTag("save_category_button")
            ) {
                Text(
                    text = confirmLabel,
                    color = if (canSave) FlixoraCyanLight else FlixoraTextMuted,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = FlixoraTextSecondary)
            }
        }
    )
}
