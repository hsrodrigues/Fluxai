package fluxai.app

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Aviso de nova versão (aberto pelo Dashboard): logo da marca, o que mudou, salto de versão e progresso do download
@Composable
fun DialogoNovaVersao(
    versao: Long, urlApk: String, novidades: List<String>,
    colorSurface: Color, colorBg: Color, colorAccent: Color, colorTextPrimary: Color, colorTextSecondary: Color,
    onFechar: () -> Unit
) {
    val context = LocalContext.current
    // Visual da marca (mesmo da splash): faixa escura com a logo e o salto de versão em destaque
    androidx.compose.ui.window.Dialog(onDismissRequest = { }) {
        Surface(shape = RoundedCornerShape(28.dp), color = colorSurface, modifier = Modifier.fillMaxWidth()) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier.fillMaxWidth().height(150.dp).background(Brush.verticalGradient(listOf(FundoMarca, FundoMarcaRoxo))),
                    contentAlignment = Alignment.Center
                ) {
                    Box(Modifier.size(170.dp).background(Brush.radialGradient(listOf(RoxoMarca.copy(alpha = 0.35f), Color.Transparent)), CircleShape))
                    Image(painterResource(R.drawable.logo_app), "Logo FluxAí", modifier = Modifier.size(170.dp), contentScale = ContentScale.Fit)
                }

                Column(Modifier.padding(horizontal = 24.dp, vertical = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Surface(shape = RoundedCornerShape(50), color = colorAccent.copy(alpha = 0.12f)) {
                        Row(Modifier.padding(horizontal = 12.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.SystemUpdate, null, tint = colorAccent, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("NOVA VERSÃO", fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp, color = colorAccent)
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text("Tem novidade no FluxAí", fontWeight = FontWeight.Black, fontSize = 21.sp, color = colorTextPrimary, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                    Spacer(Modifier.height(6.dp))
                    if (novidades.isEmpty()) {
                        Text(
                            "Preparamos melhorias e novas funções para deixar sua gestão financeira ainda mais inteligente.",
                            fontSize = 14.sp, color = colorTextSecondary, textAlign = androidx.compose.ui.text.style.TextAlign.Center, lineHeight = 20.sp
                        )
                    } else {
                        // O que mudou nesta versão
                        Column(Modifier.fillMaxWidth().heightIn(max = 180.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            novidades.forEach { n ->
                                Row {
                                    Box(Modifier.padding(top = 7.dp).size(6.dp).background(colorAccent, CircleShape))
                                    Spacer(Modifier.width(8.dp))
                                    Text(n, fontSize = 13.sp, color = colorTextSecondary, lineHeight = 18.sp)
                                }
                            }
                        }
                    }

                    // Versão instalada -> versão nova
                    Spacer(Modifier.height(16.dp))
                    Surface(shape = RoundedCornerShape(14.dp), color = colorBg, modifier = Modifier.fillMaxWidth()) {
                        Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("Instalada", fontSize = 11.sp, color = colorTextSecondary)
                                Text("v${BuildConfig.VERSION_NAME}", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = colorTextSecondary)
                            }
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = colorTextSecondary, modifier = Modifier.padding(horizontal = 16.dp))
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("Nova", fontSize = 11.sp, color = colorAccent)
                                Text("v1.0.$versao", fontSize = 15.sp, fontWeight = FontWeight.Black, color = colorAccent)
                            }
                        }
                    }

                    Spacer(Modifier.height(16.dp))
                    // Fica aberto mostrando o andamento; o instalador do Android abre sozinho ao terminar
                    ProgressoAtualizacao(colorAccent, colorTextSecondary)
                    val baixandoUpdate = EstadoAtualizacao.baixando
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = { baixarEInstalarApk(context, urlApk, versao) },
                        modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = colorAccent)
                    ) {
                        Icon(if (baixandoUpdate) Icons.Default.Refresh else Icons.Default.Download, null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (baixandoUpdate) "Recomeçar download" else if (EstadoAtualizacao.erro != null) "Tentar de novo" else "Atualizar agora", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    }
                    TextButton(onClick = { onFechar() }, modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
                        Text(if (baixandoUpdate) "Fechar (o download continua)" else "Instalar depois", color = colorTextSecondary, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }
    }
}
