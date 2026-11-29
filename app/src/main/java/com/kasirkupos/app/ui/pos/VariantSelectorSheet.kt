package com.kasirkupos.app.ui.pos

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.kasirkupos.app.core.format.RupiahFormatter
import com.kasirkupos.app.core.ui.StatusBadge
import com.kasirkupos.app.domain.model.Product
import com.kasirkupos.app.domain.model.SelectedVariant
import com.kasirkupos.app.domain.session.CartCalculator
import com.kasirkupos.app.ui.theme.KasirKuTheme

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun VariantSelectorSheet(
    product: Product,
    onConfirm: (List<SelectedVariant>, String, Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val selectedByGroup = remember(product.id) { mutableStateMapOf<Long, Set<Long>>() }
    var note by remember(product.id) { mutableStateOf("") }
    var quantity by remember(product.id) { mutableIntStateOf(1) }

    val selectedVariants = product.variantGroups.flatMap { group ->
        val selectedIds = selectedByGroup[group.id].orEmpty()
        group.options
            .filter { it.id in selectedIds }
            .map { option ->
                SelectedVariant(
                    groupId = group.id,
                    groupName = group.name,
                    optionId = option.id,
                    optionName = option.name,
                    additionalPrice = option.additionalPrice,
                )
            }
    }
    val validationError = CartCalculator.validateVariantSelection(product.variantGroups, selectedByGroup)
    val lineTotal = CartCalculator.calculateLineTotal(product.basePrice, selectedVariants, quantity)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = MaterialTheme.shapes.large,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "TAMBAH KE PESANAN",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = product.name,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Harga dasar ${RupiahFormatter.format(product.basePrice)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.heightIn(min = 48.dp).widthIn(min = 48.dp),
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Tutup pilihan varian")
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                product.variantGroups.forEach { group ->
                    val chosenIds = selectedByGroup[group.id].orEmpty()
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = group.name,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            if (group.isRequired) {
                                StatusBadge(
                                    text = "WAJIB PILIH",
                                    containerColor = KasirKuTheme.extendedColors.warningContainer,
                                    contentColor = KasirKuTheme.extendedColors.onWarningContainer,
                                )
                            } else {
                                Text(
                                    text = if (group.isMultiSelect) "Opsional, bisa pilih lebih dari satu" else "Opsional",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            group.options.forEach { option ->
                                val isSelected = option.id in chosenIds
                                Surface(
                                    shape = MaterialTheme.shapes.small,
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant
                                    },
                                    border = BorderStroke(
                                        width = if (isSelected) 2.dp else 1.dp,
                                        color = if (isSelected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.outline
                                        },
                                    ),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .clickable(
                                            role = if (group.isMultiSelect) Role.Checkbox else Role.RadioButton,
                                        ) {
                                            selectedByGroup[group.id] = if (group.isMultiSelect) {
                                                if (isSelected) chosenIds - option.id else chosenIds + option.id
                                            } else {
                                                if (isSelected && !group.isRequired) emptySet() else setOf(option.id)
                                            }
                                        },
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        if (isSelected) {
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                        Column {
                                            Text(
                                                text = option.name,
                                                style = MaterialTheme.typography.labelLarge,
                                                color = MaterialTheme.colorScheme.onSurface,
                                            )
                                            Text(
                                                text = if (option.additionalPrice > 0) {
                                                    "+${RupiahFormatter.format(option.additionalPrice)}"
                                                } else {
                                                    "Rp 0"
                                                },
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Catatan pesanan",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        placeholder = { Text("Tambahkan catatan pesanan") },
                        singleLine = false,
                        maxLines = 2,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            if (validationError != null) {
                Text(
                    text = validationError,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedIconButton(
                        onClick = { if (quantity > 1) quantity -= 1 },
                        enabled = quantity > 1,
                        modifier = Modifier.heightIn(min = 48.dp).widthIn(min = 48.dp),
                    ) {
                        Icon(Icons.Default.Remove, contentDescription = "Kurangi jumlah")
                    }
                    Text(
                        text = quantity.toString(),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    OutlinedIconButton(
                        onClick = { quantity += 1 },
                        modifier = Modifier.heightIn(min = 48.dp).widthIn(min = 48.dp),
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Tambah jumlah")
                    }
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "HARGA ITEM",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = RupiahFormatter.format(lineTotal),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }

            Button(
                onClick = { onConfirm(selectedVariants, note, quantity) },
                enabled = validationError == null,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 54.dp),
                shape = MaterialTheme.shapes.small,
            ) {
                Text(
                    text = "Tambah ke Keranjang · ${RupiahFormatter.format(lineTotal)}",
                    style = MaterialTheme.typography.labelLarge,
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
        }
    }
}
