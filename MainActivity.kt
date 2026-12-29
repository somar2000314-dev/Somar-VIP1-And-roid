package com.somar.vip

import android.content.Intent
import android.graphics.Bitmap
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.android.gms.mlkit.vision.codescanner.GmsBarcodeScanning
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter

private val Gold = Color(0xFFD4AF37)
private val Black = Color(0xFF101010)
private val Panel = Color(0xFF1D1D1D)
private val Muted = Color(0xFFBDBDBD)

class MainActivity : ComponentActivity() {
    private lateinit var database: DatabaseHelper

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        database = DatabaseHelper(this)

        setContent {
            var customers by remember { mutableStateOf(database.getCustomers()) }
            var rewardEvery by remember {
                mutableIntStateOf(getPreferences(MODE_PRIVATE).getInt("reward_every", 5))
            }
            var showAdd by remember { mutableStateOf(false) }
            var editing by remember { mutableStateOf<Customer?>(null) }
            var selected by remember { mutableStateOf<Customer?>(null) }
            var showSettings by remember { mutableStateOf(false) }
            var message by remember { mutableStateOf<String?>(null) }

            fun refresh() { customers = database.getCustomers() }

            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = Gold,
                    secondary = Gold,
                    background = Black,
                    surface = Panel,
                    onPrimary = Black,
                    onBackground = Color.White,
                    onSurface = Color.White
                )
            ) {
                Scaffold(
                    containerColor = Black,
                    floatingActionButton = {
                        FloatingActionButton(
                            onClick = { showAdd = true },
                            containerColor = Gold,
                            contentColor = Black
                        ) { Text("+", fontSize = 28.sp, fontWeight = FontWeight.Bold) }
                    }
                ) { padding ->
                    Column(
                        modifier = Modifier.fillMaxSize().padding(padding).padding(18.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("SOMAR", color = Gold, fontSize = 28.sp, fontWeight = FontWeight.Black)
                                Text("GENTS SALON  •  VIP MEMBERS", color = Muted, fontSize = 11.sp)
                            }
                            TextButton(onClick = { showSettings = true }) {
                                Text("الإعدادات", color = Gold)
                            }
                        }
                        Spacer(Modifier.height(20.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            StatCard("العملاء", customers.size.toString(), Modifier.weight(1f))
                            StatCard("الزيارات", customers.sumOf { it.visits }.toString(), Modifier.weight(1f))
                            StatCard("المكافآت", customers.sumOf { it.rewards }.toString(), Modifier.weight(1f))
                        }
                        Spacer(Modifier.height(18.dp))
                        Button(
                            onClick = {
                                GmsBarcodeScanning.getClient(this@MainActivity).startScan()
                                    .addOnSuccessListener { barcode ->
                                        val value = barcode.rawValue.orEmpty()
                                        val customer = database.addVisit(value, rewardEvery)
                                        refresh()
                                        if (customer == null) message = "لم يتم العثور على بطاقة بهذا الرمز"
                                        else {
                                            selected = customer
                                            message = "تم تسجيل زيارة العميل ${customer.name}"
                                        }
                                    }
                                    .addOnFailureListener { message = "تعذر تشغيل الماسح. حاول مرة أخرى." }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Black)
                        ) { Text("مسح بطاقة العميل وتسجيل زيارة", fontWeight = FontWeight.Bold) }
                        Spacer(Modifier.height(18.dp))
                        Text("قائمة العملاء", color = Gold, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(8.dp))
                        if (customers.isEmpty()) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text("لا يوجد عملاء بعد. اضغط + لإضافة أول عميل.", color = Muted)
                            }
                        } else {
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                                items(customers, key = { it.id }) { customer ->
                                    CustomerRow(
                                        customer = customer,
                                        onOpen = { selected = customer },
                                        onEdit = { editing = customer },
                                        onDelete = {
                                            database.deleteCustomer(customer.id)
                                            refresh()
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                if (showAdd || editing != null) {
                    CustomerDialog(
                        initial = editing,
                        onDismiss = { showAdd = false; editing = null },
                        onSave = { name, phone ->
                            database.saveCustomer(editing?.id, name, phone)
                            showAdd = false
                            editing = null
                            refresh()
                        }
                    )
                }

                selected?.let { customer ->
                    CustomerCardDialog(
                        customer = customer,
                        onDismiss = { selected = null },
                        onShare = { shareCustomer(customer) }
                    )
                }

                if (showSettings) {
                    SettingsDialog(
                        current = rewardEvery,
                        onDismiss = { showSettings = false },
                        onSave = { value ->
                            rewardEvery = value.coerceIn(2, 100)
                            getPreferences(MODE_PRIVATE).edit().putInt("reward_every", rewardEvery).apply()
                            showSettings = false
                        }
                    )
                }

                message?.let { text ->
                    AlertDialog(
                        onDismissRequest = { message = null },
                        confirmButton = { TextButton(onClick = { message = null }) { Text("حسناً", color = Gold) } },
                        title = { Text("Somar VIP") },
                        text = { Text(text) },
                        containerColor = Panel
                    )
                }
            }
        }
    }

    private fun shareCustomer(customer: Customer) {
        val text = """
            بطاقة Somar VIP
            الاسم: ${customer.name}
            رقم الهاتف: ${customer.phone}
            رمز العضوية: ${customer.qrCode}
            الزيارات: ${customer.visits}
            شكراً لثقتك بـ Somar Gents Salon
        """.trimIndent()
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        startActivity(Intent.createChooser(intent, "مشاركة بطاقة VIP"))
    }
}

@Composable
private fun StatCard(title: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier, colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(14.dp)) {
        Column(Modifier.padding(12.dp)) {
            Text(title, color = Muted, fontSize = 12.sp)
            Text(value, color = Gold, fontSize = 23.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun CustomerRow(
    customer: Customer,
    onOpen: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Panel),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(13.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(customer.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text(customer.phone, color = Muted, fontSize = 12.sp)
                }
                Text("${customer.stamps} ختم", color = Gold, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(5.dp))
            Text("الزيارات: ${customer.visits}    المكافآت: ${customer.rewards}", color = Muted, fontSize = 12.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TextButton(onClick = onOpen) { Text("البطاقة", color = Gold) }
                TextButton(onClick = onEdit) { Text("تعديل", color = Muted) }
                TextButton(onClick = onDelete) { Text("حذف", color = Color(0xFFE57373)) }
            }
        }
    }
}

@Composable
private fun CustomerDialog(
    initial: Customer?,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit
) {
    var name by remember(initial) { mutableStateOf(initial?.name.orEmpty()) }
    var phone by remember(initial) { mutableStateOf(initial?.phone.orEmpty()) }
    var error by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "إضافة عميل" else "تعديل بيانات العميل") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("اسم العميل") }, singleLine = true)
                OutlinedTextField(phone, { phone = it }, label = { Text("رقم الهاتف") }, singleLine = true)
                if (error) Text("يرجى إدخال اسم العميل ورقم الهاتف", color = Color.Red)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (name.isBlank() || phone.isBlank()) error = true else onSave(name, phone)
            }) { Text("حفظ", color = Gold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } },
        containerColor = Panel
    )
}

@Composable
private fun CustomerCardDialog(customer: Customer, onDismiss: () -> Unit, onShare: () -> Unit) {
    val qrBitmap = remember(customer.qrCode) { createQrBitmap(customer.qrCode) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("بطاقة Somar VIP", color = Gold) },
        text = {
            Column(
                Modifier.fillMaxWidth().background(Black, RoundedCornerShape(16.dp)).padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("SOMAR", color = Gold, fontSize = 24.sp, fontWeight = FontWeight.Black)
                Text("GENTS SALON", color = Color.White, fontSize = 11.sp)
                Spacer(Modifier.height(12.dp))
                qrBitmap?.let {
                    Image(it.asImageBitmap(), contentDescription = "QR Code", modifier = Modifier.size(180.dp))
                }
                Spacer(Modifier.height(10.dp))
                Text(customer.name, color = Gold, fontWeight = FontWeight.Bold)
                Text(customer.phone, color = Color.White)
                Text("الزيارات ${customer.visits}  •  الأختام ${customer.stamps}", color = Muted, fontSize = 12.sp)
            }
        },
        confirmButton = { TextButton(onClick = onShare) { Text("مشاركة البطاقة", color = Gold) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إغلاق") } },
        containerColor = Panel
    )
}

@Composable
private fun SettingsDialog(current: Int, onDismiss: () -> Unit, onSave: (Int) -> Unit) {
    var value by remember { mutableStateOf(current.toString()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("إعدادات نظام الولاء") },
        text = {
            Column {
                Text("عدد الزيارات المطلوبة للحصول على مكافأة")
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value, { value = it.filter(Char::isDigit).take(3) }, singleLine = true)
                Text("يمكن اختيار عدد بين 2 و100 زيارة.", color = Muted, fontSize = 12.sp)
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(value.toIntOrNull() ?: current) }) { Text("حفظ", color = Gold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } },
        containerColor = Panel
    )
}

private fun createQrBitmap(value: String): Bitmap? {
    return try {
        val matrix = QRCodeWriter().encode(value, BarcodeFormat.QR_CODE, 420, 420)
        val bitmap = Bitmap.createBitmap(420, 420, Bitmap.Config.ARGB_8888)
        for (x in 0 until 420) {
            for (y in 0 until 420) {
                bitmap.setPixel(x, y, if (matrix[x, y]) android.graphics.Color.BLACK else android.graphics.Color.WHITE)
            }
        }
        bitmap
    } catch (_: Exception) {
        null
    }
}
