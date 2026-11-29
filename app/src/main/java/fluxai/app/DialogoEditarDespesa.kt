package fluxai.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.firestore

// Edição de um lançamento do Dashboard (parcelas da mesma compra recebem a nova categoria)
@Composable
fun DialogoEditarDespesa(
    original: Despesa, workspaceUid: String, categoriasCustomList: List<String>, coresCampo: TextFieldColors,
    colorSurface: Color, colorAccent: Color, colorTextPrimary: Color, colorTextSecondary: Color, colorDivider: Color,
    ajustarFatura: (Despesa, Double) -> Unit, onFechar: () -> Unit
) {
    val banco = Firebase.firestore
    val user = Firebase.auth.currentUser ?: return
    var eDesc by remember { mutableStateOf(original.descricao) }
    var eVal by remember { mutableStateOf("%.2f".format(original.valor).replace(".", ",")) }
    var eDia by remember { mutableStateOf(original.diaVencimento.toString()) }
    var eMesAno by remember { mutableStateOf(original.mesAno) }
    var eTipo by remember { mutableStateOf(original.tipo) }
    var eFreq by remember { mutableStateOf(original.frequencia) }
    var eCat by remember { mutableStateOf(original.categoria) }
    var expandidoEditCategoria by remember { mutableStateOf(false) }
    val cats = (listOf("Moradia", "Alimentação", "Transporte", "Saúde", "Educação", "Lazer", "Empréstimo", "Cartão de Crédito", "Outros") + categoriasCustomList).distinct()
    var eStatus by remember { mutableStateOf(original.status) }

    AlertDialog(
        onDismissRequest = { onFechar() },
        containerColor = colorSurface,
        shape = RoundedCornerShape(28.dp),
        title = { Text("Editar lançamento", fontWeight = FontWeight.Bold, color = colorTextPrimary) },
        text = {
            // Chips no mesmo estilo da tela de lançamento
            val coresChip = FilterChipDefaults.filterChipColors(selectedContainerColor = colorAccent.copy(alpha = 0.14f), selectedLabelColor = colorAccent, labelColor = colorTextPrimary)
            @Composable
            fun Chip(texto: String, selecionado: Boolean, onClick: () -> Unit) = FilterChip(
                selected = selecionado, onClick = onClick, label = { Text(texto) }, shape = RoundedCornerShape(12.dp), colors = coresChip,
                border = FilterChipDefaults.filterChipBorder(enabled = true, selected = selecionado, borderColor = colorDivider, selectedBorderColor = colorAccent)
            )
            Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = eVal, onValueChange = { eVal = it }, label = { Text("Valor", color = colorTextSecondary) }, prefix = { Text("R$ ", color = colorTextPrimary) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth(),
                    colors = coresCampo, shape = FormatoCampo, singleLine = true
                )
                OutlinedTextField(
                    value = eDesc, onValueChange = { eDesc = it }, label = { Text("Descrição", color = colorTextSecondary) }, modifier = Modifier.fillMaxWidth(),
                    colors = coresCampo, shape = FormatoCampo, singleLine = true
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = eDia, onValueChange = { if(it.length <= 2) eDia = it }, label = { Text("Dia", color = colorTextSecondary) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(0.8f),
                        colors = coresCampo, shape = FormatoCampo, singleLine = true
                    )
                    OutlinedTextField(
                        value = eMesAno, onValueChange = { if(it.length <= 7) eMesAno = it }, label = { Text("Mês/ano", color = colorTextSecondary) }, modifier = Modifier.weight(1.2f),
                        colors = coresCampo, shape = FormatoCampo, singleLine = true
                    )
                }
                Box(modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = eCat, onValueChange = { }, readOnly = true, label = { Text("Categoria", color = colorTextSecondary) }, modifier = Modifier.fillMaxWidth(),
                        colors = coresCampo,
                        leadingIcon = { Icon(iconeCategoria(eCat), null, tint = corCategoria(eCat)) },
                        trailingIcon = { Icon(Icons.Default.ArrowDropDown, null, tint = colorTextSecondary) },
                        shape = FormatoCampo
                    )
                    Box(modifier = Modifier.matchParentSize().clickable { expandidoEditCategoria = !expandidoEditCategoria })
                    DropdownMenu(expanded = expandidoEditCategoria, onDismissRequest = { expandidoEditCategoria = false }, modifier = Modifier.fillMaxWidth(0.8f).background(colorSurface)) {
                        cats.forEach { c ->
                            DropdownMenuItem(
                                text = { Text(c, color = colorTextPrimary) },
                                leadingIcon = { Icon(iconeCategoria(c), null, tint = corCategoria(c), modifier = Modifier.size(20.dp)) },
                                onClick = { eCat = c; expandidoEditCategoria = false }
                            )
                        }
                    }
                }
                TituloSecaoDashboard("Frequência", colorTextSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Chip("Mensal", eFreq == "Mensal") { eFreq = "Mensal" }
                    Chip("Quinzenal", eFreq == "Quinzenal") { eFreq = "Quinzenal" }
                }
                TituloSecaoDashboard("Tipo", colorTextSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Chip("Fixa", eTipo == "Fixa") { eTipo = "Fixa" }
                    Chip("Variável", eTipo == "Variável") { eTipo = "Variável" }
                }
                TituloSecaoDashboard("Status", colorTextSecondary)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(listOf("Pago", "A pagar", "Próximo Mês", "Renegociar")) { s ->
                        Chip(s, eStatus == s) { eStatus = s }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val v = eVal.paraValor() ?: 0.0
                                    ajustarFatura(original, v - original.valor)
                    // Saldo da conta bancária acompanha mudanças de valor ou de status
                    banco.batch().also { ajustarSaldoContas(it, workspaceUid, original, original.copy(valor = v, status = eStatus)) }.commit()
                    val quemPagou: Map<String, Any?> = when {
                        eStatus == original.status -> emptyMap()
                        eStatus == "Pago" -> mapOf("pagoPor" to user.uid, "pagoPorNome" to (user.displayName?.split(" ")?.firstOrNull() ?: user.email))
                        else -> mapOf("pagoPor" to null, "pagoPorNome" to null)
                    }
                    val isParcelaOriginal = original.descricao.matches(Regex(".*\\(\\d+/\\d+\\)$"))

                    if (isParcelaOriginal) {
                        val baseDescOriginal = original.descricao.substringBeforeLast(" (")
                        // Busca só as parcelas da mesma compra (prefixo da descrição), não a coleção inteira
                        banco.collection("usuarios").document(workspaceUid).collection("despesas")
                            .whereGreaterThanOrEqualTo("descricao", "$baseDescOriginal (")
                            .whereLessThan("descricao", "$baseDescOriginal (\uf8ff")
                            .get().addOnSuccessListener { query ->
                            val batch = banco.batch()
                            query.documents.forEach { doc ->
                                val descBanco = doc.getString("descricao") ?: ""
                                if (descBanco.startsWith("$baseDescOriginal (") && descBanco.matches(Regex(".*\\(\\d+/\\d+\\)$"))) {
                                    val ref = banco.collection("usuarios").document(workspaceUid).collection("despesas").document(doc.id)
                                    if (doc.id == original.id) {
                                        batch.update(ref, mapOf("descricao" to eDesc, "valor" to v, "diaVencimento" to (eDia.toIntOrNull() ?: 1), "mesAno" to eMesAno, "categoria" to eCat, "tipo" to eTipo, "frequencia" to eFreq, "status" to eStatus) + quemPagou)
                                    } else {
                                        batch.update(ref, mapOf("categoria" to eCat))
                                    }
                                }
                            }
                            batch.commit().addOnSuccessListener { onFechar() }
                        }
                    } else {
                        banco.collection("usuarios").document(workspaceUid).collection("despesas").document(original.id).update(mapOf("descricao" to eDesc, "valor" to v, "diaVencimento" to (eDia.toIntOrNull() ?: 1), "mesAno" to eMesAno, "categoria" to eCat, "tipo" to eTipo, "frequencia" to eFreq, "status" to eStatus) + quemPagou).addOnSuccessListener { onFechar() }
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = colorAccent)
            ) { Text("Salvar", color = Color.White) }
        },
        dismissButton = {
            TextButton(onClick = { onFechar() }) { Text("Cancelar", color = colorTextSecondary) }
        }
    )
}
