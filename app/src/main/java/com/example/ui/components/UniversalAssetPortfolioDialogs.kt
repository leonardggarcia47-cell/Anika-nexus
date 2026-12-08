package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.domain.AssetLicensingRights
import com.example.domain.AssetRightScope
import com.example.domain.NftLinkStatus
import com.example.domain.PhysicalAssetForgeEngine
import com.example.domain.PortfolioAssetClass
import com.example.domain.SpecimenVerificationStatus
import com.example.domain.UniversalPortfolioAsset
import com.example.ui.AssetPortfolioUiActions
import com.example.ui.PortfolioAssetFormInput

@Composable
fun RegisterOrEditPortfolioAssetDialog(
    initialAsset: UniversalPortfolioAsset?,
    defaultClass: PortfolioAssetClass,
    defaultOwnerWallet: String,
    onDismiss: () -> Unit,
    onSubmit: (PortfolioAssetFormInput) -> Unit
) {
    val context = LocalContext.current
    val isEdit = initialAsset != null

    var assetClass by rememberSaveable { mutableStateOf((initialAsset?.assetClass ?: defaultClass).name) }
    var title by rememberSaveable { mutableStateOf(initialAsset?.title.orEmpty()) }
    var serial by rememberSaveable { mutableStateOf(initialAsset?.identitySpec?.serialNumber.orEmpty()) }
    var species by rememberSaveable {
        mutableStateOf(
            initialAsset?.identitySpec?.speciesOrMaterial
                ?: if (defaultClass == PortfolioAssetClass.GIANT_CLAM_PEARL) "Tridacna gigas" else ""
        )
    }
    var lengthMm by rememberSaveable { mutableStateOf(initialAsset?.identitySpec?.lengthMm?.toString().orEmpty()) }
    var widthMm by rememberSaveable { mutableStateOf(initialAsset?.identitySpec?.widthMm?.toString().orEmpty()) }
    var heightMm by rememberSaveable { mutableStateOf(initialAsset?.identitySpec?.heightMm?.toString().orEmpty()) }
    var weightGrams by rememberSaveable { mutableStateOf(initialAsset?.identitySpec?.weightGrams?.toString().orEmpty()) }
    var characteristics by rememberSaveable { mutableStateOf(initialAsset?.identitySpec?.identifyingCharacteristics.orEmpty()) }
    var description by rememberSaveable { mutableStateOf(initialAsset?.description.orEmpty()) }
    var ownerName by rememberSaveable { mutableStateOf(initialAsset?.ownerName ?: "Garcia Holdings LLC") }
    var ownerWallet by rememberSaveable { mutableStateOf(initialAsset?.ownerWallet ?: defaultOwnerWallet) }
    var acquisitionHistory by rememberSaveable { mutableStateOf(initialAsset?.acquisitionHistory.orEmpty()) }
    var originRegion by rememberSaveable { mutableStateOf(initialAsset?.originRegion.orEmpty()) }
    var originCompliance by rememberSaveable { mutableStateOf(initialAsset?.originComplianceNote.orEmpty()) }
    var custodyLocation by rememberSaveable { mutableStateOf(initialAsset?.custodyLocation.orEmpty()) }
    var custodyStatus by rememberSaveable { mutableStateOf(initialAsset?.custodyStatus ?: "IN_OWNER_CUSTODY") }
    var ownerDeclaredUsd by rememberSaveable { mutableStateOf(initialAsset?.ownerDeclaredValuationUsd?.toString().orEmpty()) }
    var pickedPhotoUri by rememberSaveable { mutableStateOf("") }
    var pickedPhotoCaption by rememberSaveable { mutableStateOf("") }

    val selectedClassEnum = runCatching { PortfolioAssetClass.valueOf(assetClass) }.getOrDefault(defaultClass)
    val autoCarats = weightGrams.toDoubleOrNull()?.let { PhysicalAssetForgeEngine.gramsToCarats(it) }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            pickedPhotoUri = uri.toString()
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .heightIn(max = 720.dp),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isEdit) "EDIT PORTFOLIO ASSET" else "REGISTER 1:1:1 ASSET",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "One asset → one digital identity → one linked ERC-721 NFT",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Filled.Close, contentDescription = "Close dialog")
                    }
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Asset Category", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        PortfolioAssetClass.entries.forEach { cls ->
                            FilterChip(
                                selected = selectedClassEnum == cls,
                                onClick = {
                                    assetClass = cls.name
                                    if (cls == PortfolioAssetClass.GIANT_CLAM_PEARL && species.isBlank()) {
                                        species = "Tridacna gigas"
                                    }
                                },
                                label = { Text(cls.label) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }

                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Asset Title *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("input_asset_title")
                    )
                    OutlinedTextField(
                        value = serial,
                        onValueChange = { serial = it },
                        label = { Text("Unique Serial Number * (enforced 1:1)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("input_asset_serial")
                    )
                    OutlinedTextField(
                        value = species,
                        onValueChange = { species = it },
                        label = { Text(if (selectedClassEnum.isPhysical) "Species / Material (e.g. Tridacna gigas)" else "IP Type / Medium") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (selectedClassEnum.isPhysical) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedTextField(
                                value = lengthMm,
                                onValueChange = { lengthMm = it },
                                label = { Text("L (mm)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = widthMm,
                                onValueChange = { widthMm = it },
                                label = { Text("W (mm)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = heightMm,
                                onValueChange = { heightMm = it },
                                label = { Text("H (mm)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        OutlinedTextField(
                            value = weightGrams,
                            onValueChange = { weightGrams = it },
                            label = {
                                Text(
                                    if (autoCarats != null) "Weight in grams (auto: $autoCarats ct)"
                                    else "Weight in grams (auto-converts to carats)"
                                )
                            },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("input_asset_weight_g")
                        )
                    }

                    OutlinedTextField(
                        value = characteristics,
                        onValueChange = { characteristics = it },
                        label = { Text("Identifying Characteristics (flame structure, luster, markings)") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = { Text("Description") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (!isEdit) {
                        OutlinedTextField(
                            value = ownerName,
                            onValueChange = { ownerName = it },
                            label = { Text("Documented Legal Owner *") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("input_asset_owner")
                        )
                        OutlinedTextField(
                            value = ownerWallet,
                            onValueChange = { ownerWallet = it },
                            label = { Text("Owner EVM Wallet (0x…) *") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    OutlinedTextField(
                        value = originRegion,
                        onValueChange = { originRegion = it },
                        label = { Text("Origin / Marine Region") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = originCompliance,
                        onValueChange = { originCompliance = it },
                        label = { Text("CITES / Legality & Origin Documentation Note") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(
                            value = custodyLocation,
                            onValueChange = { custodyLocation = it },
                            label = { Text("Custody / Vault Location") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = custodyStatus,
                            onValueChange = { custodyStatus = it },
                            label = { Text("Custody Status") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = acquisitionHistory,
                        onValueChange = { acquisitionHistory = it },
                        label = { Text("Acquisition History") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = ownerDeclaredUsd,
                        onValueChange = { ownerDeclaredUsd = it },
                        label = { Text("Owner-Declared Valuation USD (kept separate from appraisal)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (!isEdit) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                },
                                modifier = Modifier.heightIn(min = 48.dp).testTag("btn_pick_specimen_photo")
                            ) {
                                Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (pickedPhotoUri.isBlank()) "Attach Photo" else "Change Photo")
                            }
                            if (pickedPhotoUri.isNotBlank()) {
                                Text(
                                    text = "Photo selected",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        if (pickedPhotoUri.isNotBlank()) {
                            OutlinedTextField(
                                value = pickedPhotoCaption,
                                onValueChange = { pickedPhotoCaption = it },
                                label = { Text("Photo Caption (e.g. Dorsal macro, flame detail)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("Cancel")
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            onSubmit(
                                PortfolioAssetFormInput(
                                    title = title,
                                    description = description,
                                    assetClass = selectedClassEnum,
                                    serialNumber = serial,
                                    speciesOrMaterial = species,
                                    lengthMm = lengthMm.toDoubleOrNull(),
                                    widthMm = widthMm.toDoubleOrNull(),
                                    heightMm = heightMm.toDoubleOrNull(),
                                    weightGrams = weightGrams.toDoubleOrNull(),
                                    weightCarats = autoCarats,
                                    identifyingCharacteristics = characteristics,
                                    ownerName = ownerName,
                                    ownerWallet = ownerWallet,
                                    acquisitionHistory = acquisitionHistory,
                                    originRegion = originRegion,
                                    originComplianceNote = originCompliance,
                                    custodyLocation = custodyLocation,
                                    custodyStatus = custodyStatus,
                                    ownerDeclaredValuationUsd = ownerDeclaredUsd.toDoubleOrNull(),
                                    initialPhotoUri = pickedPhotoUri,
                                    initialPhotoCaption = pickedPhotoCaption
                                )
                            )
                        },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("btn_submit_asset_form")
                    ) {
                        Text(if (isEdit) "Save Changes" else "Register 1:1:1 Identity")
                    }
                }
            }
        }
    }
}

@Composable
fun AssetPortfolioDetailDialog(
    asset: UniversalPortfolioAsset,
    onDismiss: () -> Unit,
    onRequestEdit: () -> Unit,
    actions: AssetPortfolioUiActions,
    onSaveMetadataToDrive: (String, String) -> Unit
) {
    val context = LocalContext.current
    var innerTab by rememberSaveable { mutableIntStateOf(0) }
    val innerTabs = listOf("Identity", "Authenticity", "Provenance", "1:1 NFT", "Transfer", "Licensing")

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            actions.onAttachPhoto(asset.digitalIdentityId, uri.toString(), "Specimen photo #${asset.identitySpec.photoRefs.size + 1}")
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.96f)
                .heightIn(max = 760.dp),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = asset.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${asset.digitalIdentityId} · Serial ${asset.identitySpec.serialNumber}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(onClick = onRequestEdit, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Filled.Edit, contentDescription = "Edit asset record")
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Filled.Close, contentDescription = "Close detail dialog")
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    innerTabs.forEachIndexed { idx, label ->
                        FilterChip(
                            selected = innerTab == idx,
                            onClick = { innerTab = idx },
                            label = { Text(label) },
                            modifier = Modifier.heightIn(min = 48.dp).testTag("chip_asset_detail_tab_$idx")
                        )
                    }
                }
                HorizontalDivider(modifier = Modifier.padding(bottom = 10.dp))

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    when (innerTab) {
                        0 -> IdentityPillarContent(
                            asset = asset,
                            onPickPhoto = {
                                photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            }
                        )
                        1 -> AuthenticityPillarContent(asset = asset, actions = actions)
                        2 -> ProvenancePillarContent(asset = asset, actions = actions)
                        3 -> NftRepresentationPillarContent(
                            asset = asset,
                            actions = actions,
                            onCopyJson = { json ->
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                cm?.setPrimaryClip(ClipData.newPlainText("ERC-721 Metadata", json))
                            },
                            onSaveToDrive = onSaveMetadataToDrive
                        )
                        4 -> LegalTransferPillarContent(asset = asset, actions = actions)
                        5 -> LicensingPillarContent(asset = asset, actions = actions)
                    }
                }
            }
        }
    }
}

@Composable
private fun IdentityPillarContent(asset: UniversalPortfolioAsset, onPickPhoto: () -> Unit) {
    val s = asset.identitySpec
    DetailLine("Class", asset.assetClass.label)
    DetailLine("Digital Identity ID", asset.digitalIdentityId)
    DetailLine("Serial Number", s.serialNumber)
    DetailLine("Species / Material", s.speciesOrMaterial.ifBlank { "—" })
    if (asset.assetClass.isPhysical) {
        DetailLine("Dimensions (mm)", "${s.lengthMm ?: "—"} × ${s.widthMm ?: "—"} × ${s.heightMm ?: "—"} mm")
        DetailLine("Weight", s.weightGrams?.let { "$it g (${s.weightCarats ?: PhysicalAssetForgeEngine.gramsToCarats(it)} ct)" } ?: "—")
    }
    DetailLine("Characteristics", s.identifyingCharacteristics.ifBlank { "—" })
    DetailLine("Description", asset.description.ifBlank { "—" })
    DetailLine("Documented Owner", "${asset.ownerName}\n${asset.ownerWallet}")
    DetailLine("Custody", "${asset.custodyLocation.ifBlank { "Unspecified" }} (${asset.custodyStatus})")
    DetailLine("Origin", asset.originRegion.ifBlank { "—" })
    if (asset.originComplianceNote.isNotBlank()) DetailLine("CITES / Legality", asset.originComplianceNote)
    DetailLine("Identity SHA-256", asset.identityHashSha256)
    HorizontalDivider()
    DetailLine("Owner-Declared Value*", asset.ownerDeclaredValuationUsd?.let { formatUsd(it) } ?: "Not entered")
    DetailLine(
        "Independent Appraisal",
        asset.independentAppraisalUsd?.let {
            "${formatUsd(it)} · ${asset.independentAppraiserName} (${asset.independentAppraisalDateIso})"
        } ?: "None recorded (strictly separate from owner value)"
    )
    HorizontalDivider()
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text("Photographs (${s.photoRefs.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        OutlinedButton(onClick = onPickPhoto, modifier = Modifier.heightIn(min = 48.dp)) {
            Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("Add Photo")
        }
    }
    if (s.photoRefs.isEmpty()) {
        Text("No photos attached yet. Uses zero-permission Android Photo Picker.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    } else {
        s.photoRefs.forEach { p ->
            TerminalCard {
                Text(p.caption.ifBlank { "Specimen Photo" }, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                Text("SHA-256: ${p.sha256Digest.take(24)}… · ${formatTimestamp(p.addedAtMillis)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun AuthenticityPillarContent(asset: UniversalPortfolioAsset, actions: AssetPortfolioUiActions) {
    var labName by rememberSaveable(asset.digitalIdentityId) { mutableStateOf("") }
    var reportNum by rememberSaveable(asset.digitalIdentityId) { mutableStateOf("") }
    var examiner by rememberSaveable(asset.digitalIdentityId) { mutableStateOf("") }
    var examDate by rememberSaveable(asset.digitalIdentityId) { mutableStateOf("") }
    var summary by rememberSaveable(asset.digitalIdentityId) { mutableStateOf("") }
    var status by rememberSaveable(asset.digitalIdentityId) { mutableStateOf(SpecimenVerificationStatus.LAB_EXAMINED.name) }

    var appraisalUsd by rememberSaveable(asset.digitalIdentityId) { mutableStateOf("") }
    var appraiserName by rememberSaveable(asset.digitalIdentityId) { mutableStateOf("") }
    var appraisalDate by rememberSaveable(asset.digitalIdentityId) { mutableStateOf("") }

    StatusPill("STATUS: ${asset.verificationStatus.label.uppercase()}", StatusTone.VOLT)
    if (asset.gemologicalReports.isEmpty()) {
        Text("No scientific or gemological reports recorded yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    } else {
        asset.gemologicalReports.forEach { r ->
            TerminalCard {
                Text("${r.labName} — #${r.reportNumber}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text("Date: ${r.examDateIso}${if (r.examinerName.isNotBlank()) " · Examiner: ${r.examinerName}" else ""}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(4.dp))
                Text(r.resultSummary, style = MaterialTheme.typography.bodySmall)
                Text("Doc SHA-256: ${r.documentHashSha256.take(22)}…", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
    HorizontalDivider()
    Text("Add Gemological / Scientific Report", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
    OutlinedTextField(value = labName, onValueChange = { labName = it }, label = { Text("Lab / Institution Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        OutlinedTextField(value = reportNum, onValueChange = { reportNum = it }, label = { Text("Report # *") }, singleLine = true, modifier = Modifier.weight(1f))
        OutlinedTextField(value = examDate, onValueChange = { examDate = it }, label = { Text("Date (YYYY-MM-DD)") }, singleLine = true, modifier = Modifier.weight(1f))
    }
    OutlinedTextField(value = examiner, onValueChange = { examiner = it }, label = { Text("Examiner Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
    OutlinedTextField(value = summary, onValueChange = { summary = it }, label = { Text("Examination Result Summary *") }, minLines = 2, modifier = Modifier.fillMaxWidth())
    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        SpecimenVerificationStatus.entries.forEach { st ->
            FilterChip(
                selected = status == st.name,
                onClick = { status = st.name },
                label = { Text(st.label) },
                modifier = Modifier.heightIn(min = 48.dp)
            )
        }
    }
    Button(
        onClick = {
            actions.onAddGemologicalReport(
                asset.digitalIdentityId, labName, reportNum, examiner, examDate, summary,
                runCatching { SpecimenVerificationStatus.valueOf(status) }.getOrDefault(SpecimenVerificationStatus.LAB_EXAMINED)
            )
            labName = ""; reportNum = ""; examiner = ""; summary = ""
        },
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("btn_add_gem_report")
    ) { Text("Record Authenticity Report") }

    HorizontalDivider()
    Text("Record Independent Appraisal (Separate from Owner Value)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        OutlinedTextField(value = appraisalUsd, onValueChange = { appraisalUsd = it }, label = { Text("Appraised USD *") }, singleLine = true, modifier = Modifier.weight(1f))
        OutlinedTextField(value = appraisalDate, onValueChange = { appraisalDate = it }, label = { Text("Date ISO") }, singleLine = true, modifier = Modifier.weight(1f))
    }
    OutlinedTextField(value = appraiserName, onValueChange = { appraiserName = it }, label = { Text("Independent Appraiser / Gemologist *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
    OutlinedButton(
        onClick = {
            appraisalUsd.toDoubleOrNull()?.let { usd ->
                actions.onRecordIndependentAppraisal(asset.digitalIdentityId, usd, appraiserName, appraisalDate, "")
                appraisalUsd = ""; appraiserName = ""
            }
        },
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
    ) { Text("Save Independent Appraisal") }
}

@Composable
private fun ProvenancePillarContent(asset: UniversalPortfolioAsset, actions: AssetPortfolioUiActions) {
    val valid = remember(asset.provenanceChain) { PhysicalAssetForgeEngine.verifyProvenanceChain(asset.provenanceChain) }
    var custodyLoc by rememberSaveable(asset.digitalIdentityId) { mutableStateOf(asset.custodyLocation) }
    var docRef by rememberSaveable(asset.digitalIdentityId) { mutableStateOf("") }
    var researchRef by rememberSaveable(asset.digitalIdentityId) { mutableStateOf("") }
    var note by rememberSaveable(asset.digitalIdentityId) { mutableStateOf("") }

    StatusPill(
        label = if (valid) "SHA-256 PROVENANCE CHAIN VERIFIED (${asset.provenanceChain.size})" else "CHAIN INTEGRITY WARNING",
        tone = if (valid) StatusTone.SUCCESS else StatusTone.ERROR
    )
    if (asset.acquisitionHistory.isNotBlank()) DetailLine("Acquisition & Transfer History", asset.acquisitionHistory)
    asset.provenanceChain.asReversed().forEach { e ->
        TerminalCard {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(e.eventType, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                Text(formatTimestamp(e.timestampMillis), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(e.notes, style = MaterialTheme.typography.bodySmall)
            if (e.legalAgreementRef.isNotBlank()) {
                Text("Agreement: ${e.legalAgreementRef}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
            }
            Text("Hash: ${e.entryHash.take(18)}… ← ${e.previousHash.take(12)}…", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, fontFamily = FontFamily.Monospace)
        }
    }
    HorizontalDivider()
    Text("Append Custody / Research Record", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
    OutlinedTextField(value = custodyLoc, onValueChange = { custodyLoc = it }, label = { Text("Custody / Vault Location") }, singleLine = true, modifier = Modifier.fillMaxWidth())
    OutlinedTextField(value = docRef, onValueChange = { docRef = it }, label = { Text("Supporting Document / Agreement Ref") }, singleLine = true, modifier = Modifier.fillMaxWidth())
    OutlinedTextField(value = researchRef, onValueChange = { researchRef = it }, label = { Text("Linked Research Record Ref / DOI") }, singleLine = true, modifier = Modifier.fillMaxWidth())
    OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Provenance Note *") }, minLines = 2, modifier = Modifier.fillMaxWidth())
    OutlinedButton(
        onClick = {
            actions.onAddProvenanceRecord(asset.digitalIdentityId, "CUSTODY_DOCUMENTED", custodyLoc, docRef, note, researchRef)
            docRef = ""; researchRef = ""; note = ""
        },
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
    ) { Text("Append Chained Entry") }
}

@Composable
private fun NftRepresentationPillarContent(
    asset: UniversalPortfolioAsset,
    actions: AssetPortfolioUiActions,
    onCopyJson: (String) -> Unit,
    onSaveToDrive: (String, String) -> Unit
) {
    val nft = asset.nftLink
    val metadataJson = remember(asset) { nft.metadataJson.ifBlank { PhysicalAssetForgeEngine.buildErc721MetadataJson(asset) } }
    var contractAddr by rememberSaveable(asset.digitalIdentityId) { mutableStateOf(nft.contractAddress.ifBlank { PhysicalAssetForgeEngine.DEFAULT_COLLECTION_CONTRACT }) }
    var mintFeeWei by rememberSaveable(asset.digitalIdentityId) { mutableStateOf(nft.stagedMintFeeWei.ifBlank { "0" }) }
    var agreementRef by rememberSaveable(asset.digitalIdentityId) { mutableStateOf(nft.legalAgreementRef) }
    var legalAck by rememberSaveable(asset.digitalIdentityId) { mutableStateOf(false) }
    var ownerAuth by rememberSaveable(asset.digitalIdentityId) { mutableStateOf(false) }

    var tokenIdInput by rememberSaveable(asset.digitalIdentityId) { mutableStateOf(nft.tokenId) }
    var txHashInput by rememberSaveable(asset.digitalIdentityId) { mutableStateOf(nft.txHash) }

    StatusPill("1:1 NFT STATUS: ${nft.status.label.uppercase()} · BASE 8453", StatusTone.VOLT)
    DetailLine("Standard / Chain", "${nft.tokenStandard} · Base Mainnet (Chain ID ${nft.chainId})")
    if (nft.tokenId.isNotBlank()) DetailLine("Token ID", "#${nft.tokenId}")
    if (nft.contractAddress.isNotBlank()) DetailLine("Contract", nft.contractAddress)
    if (nft.txHash.isNotBlank()) DetailLine("Tx Hash", nft.txHash)
    DetailLine("Linked Holder Wallet", nft.linkedHolderWallet.ifBlank { asset.ownerWallet })
    DetailLine("Metadata SHA-256", nft.metadataSha256.ifBlank { "—" })

    Text(
        text = PhysicalAssetForgeEngine.LEGAL_EFFECT_DISCLAIMER,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )

    if (nft.status == NftLinkStatus.REGISTERED_ID_ONLY || nft.status == NftLinkStatus.MINT_STAGED) {
        HorizontalDivider()
        Text("Stage 1:1 ERC-721 Mint (Base 8453 · 0.05 ETH cap)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        OutlinedTextField(value = contractAddr, onValueChange = { contractAddr = it }, label = { Text("ERC-721 Contract Address") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = mintFeeWei, onValueChange = { mintFeeWei = it }, label = { Text("Mint Fee (wei, <= 50000000000000000)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = agreementRef, onValueChange = { agreementRef = it }, label = { Text("Executed Ownership Agreement Ref *") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("input_nft_agreement_ref"))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = legalAck, onCheckedChange = { legalAck = it }, modifier = Modifier.testTag("chk_nft_legal_ack"))
            Text("I acknowledge legal title depends on the executed ownership agreement and applicable law, not token minting alone.", style = MaterialTheme.typography.labelSmall)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = ownerAuth, onCheckedChange = { ownerAuth = it }, modifier = Modifier.testTag("chk_nft_owner_auth"))
            Text("I authorize staging this single 1:1 NFT mint preview (non-autonomous).", style = MaterialTheme.typography.labelSmall)
        }
        Button(
            onClick = { actions.onStageNftMint(asset.digitalIdentityId, contractAddr, mintFeeWei, agreementRef, legalAck, ownerAuth) },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("btn_stage_1to1_nft_mint")
        ) { Text("Stage 1:1 Base NFT Mint") }

        HorizontalDivider()
        Text("Confirm Minted On-Chain Receipt", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        OutlinedTextField(value = tokenIdInput, onValueChange = { tokenIdInput = it }, label = { Text("Minted Token ID *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = txHashInput, onValueChange = { txHashInput = it }, label = { Text("Base Tx Hash (0x + 64 hex) *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedButton(
            onClick = { actions.onConfirmNftReceipt(asset.digitalIdentityId, tokenIdInput, contractAddr, txHashInput) },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
        ) { Text("Verify & Link Mint Receipt") }
    }

    HorizontalDivider()
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = { onCopyJson(metadataJson) }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
            Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("Copy JSON")
        }
        OutlinedButton(
            onClick = { onSaveToDrive("${asset.digitalIdentityId}_erc721_metadata.json", metadataJson) },
            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
        ) {
            Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("Save to Drive")
        }
    }
    TerminalCard {
        Text(
            text = metadataJson.take(1800),
            style = MaterialTheme.typography.labelSmall,
            fontFamily = FontFamily.Monospace,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun LegalTransferPillarContent(asset: UniversalPortfolioAsset, actions: AssetPortfolioUiActions) {
    var newOwner by rememberSaveable(asset.digitalIdentityId) { mutableStateOf("") }
    var newWallet by rememberSaveable(asset.digitalIdentityId) { mutableStateOf("") }
    var newCustody by rememberSaveable(asset.digitalIdentityId) { mutableStateOf(asset.custodyLocation) }
    var agreementRef by rememberSaveable(asset.digitalIdentityId) { mutableStateOf("") }
    var txHash by rememberSaveable(asset.digitalIdentityId) { mutableStateOf("") }
    var note by rememberSaveable(asset.digitalIdentityId) { mutableStateOf("") }
    var legalAck by rememberSaveable(asset.digitalIdentityId) { mutableStateOf(false) }
    var ownerAuth by rememberSaveable(asset.digitalIdentityId) { mutableStateOf(false) }

    DetailLine("Current Legal Owner", "${asset.ownerName}\n${asset.ownerWallet}")
    DetailLine("Current Custody", asset.custodyLocation.ifBlank { asset.custodyStatus })
    Text(
        text = "Updating ownership here records the legal transfer, new custody location, linked NFT holder wallet, and SHA-256 provenance entry. Legal validity requires an executed ownership transfer agreement under applicable law.",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    OutlinedTextField(value = newOwner, onValueChange = { newOwner = it }, label = { Text("New Documented Legal Owner *") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("input_transfer_owner"))
    OutlinedTextField(value = newWallet, onValueChange = { newWallet = it }, label = { Text("New Owner EVM Wallet (0x…) *") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("input_transfer_wallet"))
    OutlinedTextField(value = newCustody, onValueChange = { newCustody = it }, label = { Text("Updated Custody / Vault Location") }, singleLine = true, modifier = Modifier.fillMaxWidth())
    OutlinedTextField(value = agreementRef, onValueChange = { agreementRef = it }, label = { Text("Executed Transfer Agreement Ref *") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("input_transfer_agreement"))
    OutlinedTextField(value = txHash, onValueChange = { txHash = it }, label = { Text("On-Chain Transfer Tx Hash (optional, 0x…)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
    OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Witness / Notary / Transfer Notes") }, minLines = 2, modifier = Modifier.fillMaxWidth())
    Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked = legalAck, onCheckedChange = { legalAck = it })
        Text("An enforceable written ownership agreement accompanies this transfer.", style = MaterialTheme.typography.labelSmall)
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked = ownerAuth, onCheckedChange = { ownerAuth = it })
        Text("Human owner / Founder Admin authorizes updating ownership & custody records.", style = MaterialTheme.typography.labelSmall)
    }
    Button(
        onClick = {
            actions.onExecuteLegalTransfer(asset.digitalIdentityId, newOwner, newWallet, newCustody, agreementRef, note, legalAck, ownerAuth, txHash)
        },
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("btn_execute_legal_transfer")
    ) { Text("Record Legal Ownership Transfer") }
}

@Composable
private fun LicensingPillarContent(asset: UniversalPortfolioAsset, actions: AssetPortfolioUiActions) {
    var repro by rememberSaveable(asset.digitalIdentityId) { mutableStateOf(asset.licensing.reproduction.name) }
    var display by rememberSaveable(asset.digitalIdentityId) { mutableStateOf(asset.licensing.displayExhibition.name) }
    var commercial by rememberSaveable(asset.digitalIdentityId) { mutableStateOf(asset.licensing.commercialUse.name) }
    var ipRight by rememberSaveable(asset.digitalIdentityId) { mutableStateOf(asset.licensing.intellectualProperty.name) }
    var licRef by rememberSaveable(asset.digitalIdentityId) { mutableStateOf(asset.licensing.licenseAgreementRef) }
    var note by rememberSaveable(asset.digitalIdentityId) { mutableStateOf(asset.licensing.rightsHolderNote) }

    Text(
        text = "Specify each right independently from physical possession and ERC-721 token ownership.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    RightScopeSelector("1. Reproduction Rights", repro) { repro = it }
    RightScopeSelector("2. Display & Exhibition Rights", display) { display = it }
    RightScopeSelector("3. Commercial Use Rights", commercial) { commercial = it }
    RightScopeSelector("4. Intellectual Property Rights", ipRight) { ipRight = it }
    OutlinedTextField(value = licRef, onValueChange = { licRef = it }, label = { Text("License Agreement Reference") }, singleLine = true, modifier = Modifier.fillMaxWidth())
    OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Rights Holder Note / Restrictions") }, minLines = 2, modifier = Modifier.fillMaxWidth())
    Button(
        onClick = {
            actions.onUpdateLicensing(
                asset.digitalIdentityId,
                AssetLicensingRights(
                    reproduction = runCatching { AssetRightScope.valueOf(repro) }.getOrDefault(AssetRightScope.RETAINED_BY_CREATOR),
                    displayExhibition = runCatching { AssetRightScope.valueOf(display) }.getOrDefault(AssetRightScope.TRANSFERRED_TO_OWNER),
                    commercialUse = runCatching { AssetRightScope.valueOf(commercial) }.getOrDefault(AssetRightScope.RESTRICTED_APPROVAL_REQUIRED),
                    intellectualProperty = runCatching { AssetRightScope.valueOf(ipRight) }.getOrDefault(AssetRightScope.RETAINED_BY_CREATOR),
                    rightsHolderNote = note.trim(),
                    licenseAgreementRef = licRef.trim()
                )
            )
        },
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("btn_save_licensing_rights")
    ) { Text("Save Licensing Rights") }
}

@Composable
private fun RightScopeSelector(label: String, selectedName: String, onSelect: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            AssetRightScope.entries.forEach { scope ->
                FilterChip(
                    selected = selectedName == scope.name,
                    onClick = { onSelect(scope.name) },
                    label = { Text(scope.label) },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
        }
    }
}

@Composable
private fun DetailLine(label: String, value: String) {
    Column {
        Text(label.uppercase(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
    }
}
