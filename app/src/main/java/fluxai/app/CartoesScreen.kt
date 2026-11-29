package fluxai.app

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import java.util.Calendar
import java.util.Locale
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.Image
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.firestore
import fluxai.app.ui.theme.LocalAccentColor
import fluxai.app.ui.theme.LocalDarkTheme
import kotlinx.coroutines.launch

private val listaBandeiras = listOf("Mastercard", "Visa", "Elo", "Amex", "Hipercard")

// Campos do formulário de cartão: o mesmo para criar (id nulo) e editar
private class FormCartao(val id: String?, nome: String = "", final4: String = "", validade: String = "", bandeira: String = "Mastercard",
                         limite: String = "", diaF: String = "", diaV: String = "") {
    var nome by mutableStateOf(nome)
    var final4 by mutableStateOf(final4)
    var validade by mutableStateOf(validade) // só dígitos, MMAA
    var bandeira by mutableStateOf(bandeira)
    var limite by mutableStateOf(limite)
    var diaF by mutableStateOf(diaF)
    var diaV by mutableStateOf(diaV)
    var tentouSalvar by mutableStateOf(false)

    val erroNome get() = nome.isBlank()
    val erroLimite get() = (limite.paraValor() ?: 0.0) <= 0.0
    val erroValidade get() = validade.isNotEmpty() && (validade.length != 4 || validade.take(2).toInt() !in 1..12)
    val erroDiaF get() = diaF.toIntOrNull() !in 1..31
    val erroDiaV get() = diaV.toIntOrNull() !in 1..31
    val valido get() = !erroNome && !erroLimite && !erroValidade && !erroDiaF && !erroDiaV
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CartoesScreen(
    onLogout: () -> Unit,
    onAbrirDashboard: () -> Unit,
    onAbrirLancamento: () -> Unit,
    onAbrirAnalytics: () -> Unit,
    onAbrirSettings: () -> Unit,
    onAbrirSobre: () -> Unit,
    onAbrirManutencao: () -> Unit,
    onAbrirCartoes: () -> Unit,
    onAbrirCaixinhas: () -> Unit,
    onAbrirAssinaturas: () -> Unit,
    onAbrirCelular: () -> Unit
) {
    val context = LocalContext.current
    val user = Firebase.auth.currentUser ?: return
    val isDark = LocalDarkTheme.current
    val colorAccent = LocalAccentColor.current
    val coroutineScope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val colorBg = if (isDark) Color(0xFF0F0F0F) else Color(0xFFF4F7FA)
    val colorSurface = if (isDark) Color(0xFF1A1A1A) else Color.White
    val colorTextPrimary = if (isDark) Color.White else Color(0xFF1A1A1A)

    // =========================================================================
    // === CHAVE MESTRA DA SINCRONIZAÇÃO FAMILIAR ===
    // =========================================================================
    val sharedPref = context.getSharedPreferences("AppPrefs", Context.MODE_PRIVATE)
    val workspaceUid = sharedPref.getString("workspace_uid", user.uid) ?: user.uid
    // =========================================================================

    val vm: CartoesViewModel = viewModel()
    LaunchedEffect(workspaceUid) { vm.observar(workspaceUid) }
    val cartoes by vm.cartoes.collectAsStateWithLifecycle()

    var form by remember { mutableStateOf<FormCartao?>(null) }
    var salvando by remember { mutableStateOf(false) }
    var cartaoParaExcluir by remember { mutableStateOf<Cartao?>(null) }
    var cartaoFatura by remember { mutableStateOf<Cartao?>(null) }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = { MenuLateral(drawerState, coroutineScope, "cartoes", onAbrirDashboard, onAbrirLancamento, onAbrirAnalytics, onAbrirSettings, onAbrirSobre, onAbrirManutencao, onLogout, onAbrirCartoes, onAbrirCaixinhas, onAbrirAssinaturas, onAbrirCelular) }
    ) {
        Scaffold(
            topBar = {
                CenterAlignedTopAppBar(
                    title = { Text("Cartões", fontSize = 18.sp, fontWeight = FontWeight.Bold) },
                    navigationIcon = { IconButton(onClick = { coroutineScope.launch { drawerState.open() } }) { Icon(Icons.Default.Menu, "Abrir menu") } },
                    colors = TopAppBarDefaults.centerAlignedTopAppBarColors(containerColor = colorBg)
                )
            },
            floatingActionButton = {
                ExtendedFloatingActionButton(onClick = { form = FormCartao(null) }, containerColor = colorAccent, contentColor = Color.White, icon = { Icon(Icons.Default.Add, null) }, text = { Text("Novo cartão") })
            },
            containerColor = colorBg
        ) { padding ->
            LazyColumn(modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp)) {
                item {
                    val moeda = java.text.NumberFormat.getCurrencyInstance(Locale("pt", "BR"))
                    val limiteTotal = cartoes.sumOf { it.limite }
                    val faturaTotal = cartoes.sumOf { it.faturaAtual }
                    val uso = if (limiteTotal > 0) (faturaTotal / limiteTotal).toFloat().coerceIn(0f, 1f) else 0f
                    val corUso = corUsoLimite(uso, colorAccent)
                    Surface(
                        shape = RoundedCornerShape(20.dp), color = colorSurface,
                        border = BorderStroke(1.dp, if (isDark) Color(0xFF2C2C2C) else Color(0xFFE5E7EB)),
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 12.dp)
                    ) {
                        Column(Modifier.padding(18.dp)) {
                            Text("Limite disponível", fontSize = 12.sp, color = Color(0xFF9CA3AF))
                            Text(moeda.format(limiteTotal - faturaTotal), fontSize = 30.sp, fontWeight = FontWeight.Black, color = colorTextPrimary)
                            if (limiteTotal > 0) {
                                Spacer(Modifier.height(10.dp))
                                LinearProgressIndicator(progress = { uso }, modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape), color = corUso, trackColor = corUso.copy(alpha = 0.12f))
                                Spacer(Modifier.height(6.dp))
                                Text("${moeda.format(faturaTotal)} em faturas · ${(uso * 100).toInt()}% do limite total", fontSize = 12.sp, color = Color(0xFF9CA3AF))
                            }
                        }
                    }
                }

                // Melhor cartão para comprar hoje: o que mais demora para fechar a fatura (compra cai na próxima)
                val melhor = cartoes.filter { it.limite - it.faturaAtual > 0 }.maxByOrNull { diasAteDia(it.diaFechamento) }
                if (cartoes.size > 1 && melhor != null) {
                    item {
                        val dias = diasAteDia(melhor.diaFechamento)
                        val diasPagar = dias + diasEntre(melhor.diaFechamento, melhor.diaVencimento)
                        Surface(
                            shape = RoundedCornerShape(16.dp), color = colorAccent.copy(alpha = 0.10f),
                            border = BorderStroke(1.dp, colorAccent.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)
                        ) {
                            Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(38.dp).background(colorAccent.copy(alpha = 0.18f), CircleShape), contentAlignment = Alignment.Center) {
                                    Icon(Icons.Default.AutoAwesome, null, tint = colorAccent, modifier = Modifier.size(20.dp))
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text("Melhor cartão para comprar hoje", fontSize = 11.sp, color = Color(0xFF9CA3AF))
                                    Text(melhor.nome, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = colorTextPrimary)
                                    Text(
                                        if (dias == 0) "A fatura fecha hoje: compras a partir de amanhã vão para a próxima"
                                        else "A fatura só fecha em $dias ${if (dias == 1) "dia" else "dias"} · cerca de $diasPagar dias para pagar",
                                        fontSize = 12.sp, color = Color(0xFF9CA3AF), lineHeight = 16.sp
                                    )
                                }
                            }
                        }
                    }
                }

                if (cartoes.isEmpty()) {
                    item {
                        Column(Modifier.fillMaxWidth().padding(vertical = 40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(Modifier.size(88.dp).background(colorAccent.copy(alpha = 0.1f), CircleShape), contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.CreditCard, null, Modifier.size(44.dp), tint = colorAccent)
                            }
                            Spacer(Modifier.height(16.dp))
                            Text("Nenhum cartão cadastrado", fontWeight = FontWeight.Bold, color = colorTextPrimary)
                            Text("Cadastre seus cartões para acompanhar faturas e limite.", fontSize = 13.sp, color = Color(0xFF9CA3AF), modifier = Modifier.padding(top = 4.dp))
                        }
                    }
                }
                items(cartoes, key = { it.id }) { cartao ->
                    CardCartaoCredito(
                        cartao = cartao,
                        isDark = isDark,
                        colorAccent = colorAccent,
                        onClick = { cartaoFatura = cartao },
                        onEdit = {
                            val extras = vm.extrasDe(cartao.id)
                            form = FormCartao(cartao.id, cartao.nome, extras.final4, extras.validade.filter { it.isDigit() }.take(4), cartao.bandeira,
                                cartao.limite.paraCampo(), cartao.diaFechamento.toString(), cartao.diaVencimento.toString())
                        },
                        onDelete = { cartaoParaExcluir = cartao }
                    )
                }
                item { Spacer(Modifier.height(88.dp)) } // espaço para o botão "Novo cartão" não cobrir o último
            }

            cartaoParaExcluir?.let { c ->
                AlertDialog(
                    onDismissRequest = { cartaoParaExcluir = null },
                    containerColor = colorSurface,
                    icon = { Icon(Icons.Default.DeleteForever, null, tint = Color(0xFFE53935)) },
                    title = { Text("Excluir ${c.nome}?") },
                    text = { Text("Os lançamentos já feitos neste cartão continuam no Dashboard.") },
                    confirmButton = {
                        Button(onClick = {
                            vm.excluir(c)
                            cartaoParaExcluir = null
                        }, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE53935))) { Text("Excluir") }
                    },
                    dismissButton = { TextButton(onClick = { cartaoParaExcluir = null }) { Text("Cancelar") } }
                )
            }

            form?.let { f ->
                AlertDialog(
                    onDismissRequest = { form = null },
                    containerColor = colorSurface,
                    shape = RoundedCornerShape(28.dp),
                    title = { Text(if (f.id == null) "Novo cartão" else "Editar cartão", fontWeight = FontWeight.Black) },
                    text = { FormularioCartao(f, isDark, colorAccent) },
                    confirmButton = {
                        Button(
                            onClick = {
                                f.tentouSalvar = true
                                if (f.valido) {
                                    salvando = true
                                    vm.salvar(f.id, f.nome, f.bandeira, f.final4, f.validade, f.limite.paraValor() ?: 0.0, f.diaF.toInt(), f.diaV.toInt()) { ok ->
                                        salvando = false
                                        if (ok) form = null
                                        else android.widget.Toast.makeText(context, "Não foi possível salvar o cartão.", android.widget.Toast.LENGTH_SHORT).show()
                                    }
                                }
                            },
                            enabled = !salvando,
                            colors = ButtonDefaults.buttonColors(containerColor = colorAccent)
                        ) { Text("Salvar") }
                    },
                    dismissButton = { TextButton(onClick = { form = null }) { Text("Cancelar", color = Color.Gray) } }
                )
            }

            cartaoFatura?.let { c ->
                FaturaCartaoSheet(c, workspaceUid, isDark, colorAccent, onFechar = { cartaoFatura = null })
            }
        }
    }
}

// Formulário com a prévia do cartão no topo
@Composable
private fun FormularioCartao(f: FormCartao, isDark: Boolean, colorAccent: Color) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
        PreviaCartao(f)

        OutlinedTextField(
            value = f.nome, onValueChange = { f.nome = it }, label = { Text("Nome (Ex: Nubank)") }, singleLine = true,
            isError = f.tentouSalvar && f.erroNome, supportingText = if (f.tentouSalvar && f.erroNome) {{ Text("Informe o nome do cartão") }} else null,
            modifier = Modifier.fillMaxWidth(), shape = FormatoCampo
        )

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = f.final4, onValueChange = { f.final4 = it.filter { c -> c.isDigit() }.take(4) }, label = { Text("Final (4 dígitos)") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1.4f), shape = FormatoCampo
            )
            OutlinedTextField(
                value = f.validade, onValueChange = { f.validade = it.filter { c -> c.isDigit() }.take(4) }, label = { Text("Validade") },
                placeholder = { Text("MM/AA") }, singleLine = true, visualTransformation = MascaraValidade,
                isError = f.erroValidade, supportingText = if (f.erroValidade) {{ Text("Mês inválido") }} else null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f), shape = FormatoCampo
            )
        }

        Text("Bandeira", fontSize = 12.sp, color = Color(0xFF9CA3AF))
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listaBandeiras.forEach { band ->
                val sel = f.bandeira == band
                Surface(
                    onClick = { f.bandeira = band },
                    shape = RoundedCornerShape(12.dp),
                    color = if (sel) colorAccent.copy(alpha = 0.12f) else Color.Transparent,
                    border = BorderStroke(if (sel) 2.dp else 1.dp, if (sel) colorAccent else if (isDark) Color(0xFF3A3A3A) else Color(0xFFE5E7EB))
                ) {
                    Column(Modifier.padding(horizontal = 8.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        BandeiraLogo(band)
                        Spacer(Modifier.height(4.dp))
                        Text(band, fontSize = 11.sp, fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal, color = if (isDark) Color.White else Color(0xFF1A1A1A))
                    }
                }
            }
        }

        OutlinedTextField(
            value = f.limite, onValueChange = { f.limite = it }, label = { Text("Limite total (R$)") }, singleLine = true,
            isError = f.tentouSalvar && f.erroLimite, supportingText = if (f.tentouSalvar && f.erroLimite) {{ Text("Informe um limite maior que zero") }} else null,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth(), shape = FormatoCampo
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val erroF = f.diaF.isNotEmpty() && f.erroDiaF || f.tentouSalvar && f.erroDiaF
            val erroV = f.diaV.isNotEmpty() && f.erroDiaV || f.tentouSalvar && f.erroDiaV
            OutlinedTextField(
                value = f.diaF, onValueChange = { f.diaF = it.filter { c -> c.isDigit() }.take(2) }, label = { Text("Dia do fechamento") }, singleLine = true,
                isError = erroF, supportingText = { Text(if (erroF) "Use um dia de 1 a 31" else "Ex.: 3") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f), shape = FormatoCampo
            )
            OutlinedTextField(
                value = f.diaV, onValueChange = { f.diaV = it.filter { c -> c.isDigit() }.take(2) }, label = { Text("Dia do vencimento") }, singleLine = true,
                isError = erroV, supportingText = { Text(if (erroV) "Use um dia de 1 a 31" else "Ex.: 10") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f), shape = FormatoCampo
            )
        }
    }
}

// Prévia do cartão com as mesmas cores da lista
@Composable
private fun PreviaCartao(f: FormCartao) {
    val numFormatado = "•••• •••• •••• " + f.final4.padStart(4, '•')
    val v = f.validade.padEnd(4, '•')
    val nomeFormatado = if (f.nome.isBlank()) "NOME DO CARTÃO" else f.nome.uppercase()
    Card(
        modifier = Modifier.fillMaxWidth().height(190.dp).padding(bottom = 8.dp),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(8.dp)
    ) {
        Box(modifier = Modifier.fillMaxSize().background(Brush.linearGradient(gradienteBandeira(f.bandeira)))) {
            Column(modifier = Modifier.padding(20.dp).fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(modifier = Modifier.size(width = 36.dp, height = 26.dp).clip(RoundedCornerShape(4.dp)).background(Color(0xFFFFD54F), RoundedCornerShape(4.dp)).border(1.dp, Color(0xFFFFCA28), RoundedCornerShape(4.dp)))
                        Spacer(Modifier.width(8.dp))
                        Icon(Icons.Default.Wifi, null, tint = Color.White.copy(alpha = 0.7f), modifier = Modifier.rotate(90f).size(20.dp))
                    }
                    BandeiraLogo(bandeira = f.bandeira)
                }
                Text(numFormatado, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Medium, letterSpacing = 2.sp)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
                    Text(nomeFormatado, color = Color.White.copy(alpha = 0.9f), fontSize = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), maxLines = 1)
                    Column(horizontalAlignment = Alignment.End) {
                        Text("VALIDADE", color = Color.White.copy(alpha = 0.5f), fontSize = 8.sp)
                        Text("${v.take(2)}/${v.substring(2, 4)}", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

// Mostra a validade digitada (MMAA) como MM/AA
private val MascaraValidade = VisualTransformation { texto ->
    val d = texto.text
    val saida = if (d.length > 2) d.take(2) + "/" + d.drop(2) else d
    TransformedText(AnnotatedString(saida), object : OffsetMapping {
        override fun originalToTransformed(offset: Int) = if (offset > 2) offset + 1 else offset
        override fun transformedToOriginal(offset: Int) = if (offset > 2) offset - 1 else offset.coerceAtMost(d.length)
    })
}

// Lançamentos ainda não pagos do cartão (os que compõem a fatura atual)
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FaturaCartaoSheet(cartao: Cartao, workspaceUid: String, isDark: Boolean, colorAccent: Color, onFechar: () -> Unit) {
    val moeda = remember { java.text.NumberFormat.getCurrencyInstance(Locale("pt", "BR")) }
    var lancamentos by remember { mutableStateOf<List<Despesa>?>(null) }
    var aba by remember { mutableIntStateOf(0) } // 0 = em aberto, 1 = histórico de faturas pagas
    DisposableEffect(cartao.id, workspaceUid) {
        val ouvinte = Firebase.firestore.collection("usuarios").document(workspaceUid).collection("despesas")
            .whereEqualTo("cartaoId", cartao.id)
            .addSnapshotListener { snap, _ ->
                if (snap == null) return@addSnapshotListener
                lancamentos = snap.documents.mapNotNull { runCatching { lerDespesa(it) }.getOrNull() }
                    // Mês mais antigo primeiro (mesAno é MM/yyyy), depois o dia
                    .sortedWith(compareBy<Despesa>({ it.mesAno.takeLast(4) }, { it.mesAno.take(2) }, { it.diaVencimento }))
            }
        onDispose { ouvinte.remove() }
    }
    val corTexto = if (isDark) Color.White else Color(0xFF1A1A1A)
    ModalBottomSheet(onDismissRequest = onFechar, containerColor = if (isDark) Color(0xFF1A1A1A) else Color.White) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 24.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Fatura atual", fontSize = 12.sp, color = Color(0xFF9CA3AF))
                    Text(cartao.nome, fontWeight = FontWeight.Black, fontSize = 20.sp, color = corTexto)
                }
                Text(moeda.format(cartao.faturaAtual), fontWeight = FontWeight.Black, fontSize = 20.sp, color = colorAccent)
            }
            Spacer(Modifier.height(4.dp))
            val diasF = diasAteDia(cartao.diaFechamento)
            Text(
                "${if (diasF == 0) "Fecha hoje" else "Fecha em $diasF ${if (diasF == 1) "dia" else "dias"}"} (dia ${cartao.diaFechamento}) · vence dia ${cartao.diaVencimento}",
                fontSize = 12.sp, color = Color(0xFF9CA3AF)
            )
            Spacer(Modifier.height(12.dp))
            TabRow(selectedTabIndex = aba, containerColor = Color.Transparent, contentColor = colorAccent) {
                Tab(selected = aba == 0, onClick = { aba = 0 }, text = { Text("Em aberto") })
                Tab(selected = aba == 1, onClick = { aba = 1 }, text = { Text("Histórico") })
            }
            Spacer(Modifier.height(12.dp))
            val todos = lancamentos
            val lista = todos?.filter { if (aba == 0) it.status != "Pago" else it.status == "Pago" }
            when {
                lista == null -> Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = colorAccent) }
                lista.isEmpty() -> Column(Modifier.fillMaxWidth().padding(vertical = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.ReceiptLong, null, tint = colorAccent, modifier = Modifier.size(40.dp))
                    Spacer(Modifier.height(8.dp))
                    Text(if (aba == 0) "Nenhum lançamento em aberto neste cartão" else "Nenhuma fatura paga ainda", color = Color(0xFF9CA3AF), fontSize = 13.sp)
                }
                else -> LazyColumn(Modifier.heightIn(max = 460.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    // Histórico: mês mais recente primeiro, com o total pago em cada mês
                    val porMes = if (aba == 0) listOf("" to lista) else lista.groupBy { it.mesAno }.toList().reversed()
                    porMes.forEach { (mes, itens) ->
                        if (mes.isNotEmpty()) item(key = "mes_$mes") {
                            Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("Fatura $mes", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = corTexto, modifier = Modifier.weight(1f))
                                Text(moeda.format(itens.sumOf { it.valor }), fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color(0xFF43A047))
                            }
                        }
                        items(itens, key = { it.id }) { d ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconeLancamento(d.descricao, iconeCategoria(d.categoria), corCategoria(d.categoria), tamanho = 38.dp)
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(d.descricao.removePrefix("[Cartão] "), fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = corTexto, maxLines = 1)
                                    Text("${d.categoria} · ${d.mesAno}", fontSize = 11.sp, color = Color(0xFF9CA3AF))
                                }
                                Text(moeda.format(d.valor), fontWeight = FontWeight.Bold, fontSize = 14.sp, color = corTexto)
                            }
                        }
                    }
                }
            }
        }
    }
}

// Cores do cartão por bandeira (usadas na lista e na prévia do formulário)
private fun gradienteBandeira(bandeira: String) = when (bandeira.lowercase()) {
    "visa" -> listOf(Color(0xFF1A1F71), Color(0xFF2B4FB5))
    "elo" -> listOf(Color(0xFF111111), Color(0xFF3A3A3A))
    "amex" -> listOf(Color(0xFF2E77BB), Color(0xFF5AA0DB))
    "hipercard" -> listOf(Color(0xFF8B0000), Color(0xFFB3131B))
    else -> listOf(Color(0xFF232526), Color(0xFF414345))
}

private fun corUsoLimite(uso: Float, normal: Color) = when { uso > 0.8f -> Color(0xFFE53935); uso > 0.5f -> Color(0xFFFB8C00); else -> normal }

// Dias até a próxima vez que o mês chega no dia informado (0 = hoje); dia 31 em mês curto vira o último dia
fun diasAteDia(dia: Int): Int {
    val hoje = Calendar.getInstance().apply { set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }
    val alvo = (hoje.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, dia.coerceIn(1, getActualMaximum(Calendar.DAY_OF_MONTH))) }
    if (alvo.before(hoje)) alvo.apply { set(Calendar.DAY_OF_MONTH, 1); add(Calendar.MONTH, 1); set(Calendar.DAY_OF_MONTH, dia.coerceIn(1, getActualMaximum(Calendar.DAY_OF_MONTH))) }
    return Math.round((alvo.timeInMillis - hoje.timeInMillis) / 86_400_000.0).toInt()
}

// Dias do fechamento até o vencimento (vencimento antes do fechamento = no mês seguinte)
private fun diasEntre(fechamento: Int, vencimento: Int) = if (vencimento > fechamento) vencimento - fechamento else vencimento + 30 - fechamento

// Logo da bandeira do cartão (null se a bandeira não for conhecida)
fun logoBandeiraCartao(bandeira: String): Int? = when (bandeira.lowercase()) {
    "mastercard" -> R.drawable.ic_bandeira_mastercard
    "visa" -> R.drawable.ic_bandeira_visa
    "elo" -> R.drawable.ic_bandeira_elo
    "amex" -> R.drawable.ic_bandeira_amex
    "hipercard" -> R.drawable.ic_bandeira_hipercard
    else -> null
}

@Composable
fun BandeiraLogo(bandeira: String, modifier: Modifier = Modifier) {
    val logoRes = logoBandeiraCartao(bandeira)

    if (logoRes != null) {
        // Selo branco para o logo ficar legível sobre qualquer cor de cartão
        Surface(color = Color.White, shape = RoundedCornerShape(6.dp), modifier = modifier) {
            Image(
                painter = painterResource(id = logoRes),
                contentDescription = bandeira,
                contentScale = ContentScale.Fit,
                modifier = Modifier.size(width = 48.dp, height = 30.dp).padding(horizontal = 4.dp, vertical = 3.dp)
            )
        }
    } else {
        Icon(Icons.Default.CreditCard, null, tint = Color.White, modifier = modifier)
    }
}

// Cartão da lista: toque abre os lançamentos da fatura atual
@Composable
fun CardCartaoCredito(cartao: Cartao, isDark: Boolean, colorAccent: Color, onClick: () -> Unit, onEdit: () -> Unit, onDelete: () -> Unit) {
    val moeda = remember { java.text.NumberFormat.getCurrencyInstance(Locale("pt", "BR")) }
    val progresso = if (cartao.limite > 0) (cartao.faturaAtual / cartao.limite).toFloat() else 0f
    val diasParaFechar = diasAteDia(cartao.diaFechamento)
    val diasParaVencer = diasAteDia(cartao.diaVencimento)
    val melhorDia = if (cartao.diaFechamento >= 28) 1 else cartao.diaFechamento + 1
    var menu by remember { mutableStateOf(false) }
    fun emDias(d: Int) = when (d) { 0 -> "hoje"; 1 -> "amanhã"; else -> "em $d dias" }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(22.dp),
        color = if (isDark) Color(0xFF1A1A1A) else Color.White,
        border = BorderStroke(1.dp, if (isDark) Color(0xFF2C2C2C) else Color(0xFFE5E7EB)),
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)
    ) {
        Column {
            // Frente do cartão
            Box(Modifier.fillMaxWidth().background(Brush.linearGradient(gradienteBandeira(cartao.bandeira))).padding(18.dp)) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(cartao.nome, fontWeight = FontWeight.Bold, fontSize = 17.sp, color = Color.White, modifier = Modifier.weight(1f))
                        BandeiraLogo(bandeira = cartao.bandeira)
                        Box {
                            IconButton(onClick = { menu = true }, modifier = Modifier.size(32.dp)) { Icon(Icons.Default.MoreVert, "Mais opções", tint = Color.White.copy(alpha = 0.8f)) }
                            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                                DropdownMenuItem(text = { Text("Editar") }, leadingIcon = { Icon(Icons.Default.Edit, null) }, onClick = { menu = false; onEdit() })
                                DropdownMenuItem(text = { Text("Excluir", color = Color(0xFFE53935)) }, leadingIcon = { Icon(Icons.Default.Delete, null, tint = Color(0xFFE53935)) }, onClick = { menu = false; onDelete() })
                            }
                        }
                    }
                    Spacer(Modifier.height(18.dp))
                    Text("Fatura atual", fontSize = 11.sp, color = Color.White.copy(alpha = 0.7f))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(moeda.format(cartao.faturaAtual), fontSize = 26.sp, fontWeight = FontWeight.Black, color = Color.White, modifier = Modifier.weight(1f))
                        Text("Ver lançamentos", fontSize = 12.sp, color = Color.White.copy(alpha = 0.8f))
                        Icon(Icons.Default.ChevronRight, null, tint = Color.White.copy(alpha = 0.8f), modifier = Modifier.size(18.dp))
                    }
                }
            }
            // Detalhes
            Column(Modifier.padding(16.dp)) {
                val cor = corUsoLimite(progresso, colorAccent)
                LinearProgressIndicator(progress = { progresso.coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape), color = cor, trackColor = cor.copy(alpha = 0.12f))
                Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
                    Text("${(progresso * 100).toInt()}% usado", fontSize = 12.sp, color = Color(0xFF9CA3AF), modifier = Modifier.weight(1f))
                    Text("Disponível ${moeda.format(cartao.limite - cartao.faturaAtual)}", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = if (isDark) Color.White else Color(0xFF1A1A1A))
                }
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth()) {
                    InfoCartao("Fecha", "dia ${cartao.diaFechamento} (${emDias(diasParaFechar)})", isDark, Modifier.weight(1.2f), destaque = diasParaFechar <= 2, corDestaque = Color(0xFFFB8C00))
                    InfoCartao("Vence", "dia ${cartao.diaVencimento} (${emDias(diasParaVencer)})", isDark, Modifier.weight(1.2f), destaque = diasParaVencer in 0..3 && cartao.faturaAtual > 0)
                    InfoCartao("Melhor compra", "dia $melhorDia", isDark, Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun InfoCartao(titulo: String, valor: String, isDark: Boolean, modifier: Modifier, destaque: Boolean = false, corDestaque: Color = Color(0xFFE53935)) {
    Column(modifier) {
        Text(titulo, fontSize = 11.sp, color = Color(0xFF9CA3AF))
        Text(valor, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = if (destaque) corDestaque else if (isDark) Color.White else Color(0xFF1A1A1A))
    }
}
