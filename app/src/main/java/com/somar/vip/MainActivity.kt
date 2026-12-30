
package com.somar.vip

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.*
import android.net.Uri
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.*
import androidx.core.content.FileProvider
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : Activity() {

    private lateinit var db: DatabaseHelper
    private lateinit var root: LinearLayout
    private var query = ""

    private val black = Color.rgb(15, 15, 17)
    private val panel = Color.rgb(34, 34, 37)
    private val gold = Color.rgb(218, 175, 65)
    private val lightGold = Color.rgb(255, 224, 145)
    private val cream = Color.rgb(248, 244, 230)
    private val white = Color.WHITE

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        db = DatabaseHelper(this)
        showHome()
    }

    private fun showHome() {
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(15), dp(16), dp(12))
            setBackgroundColor(black)
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }

        root.addView(TextView(this).apply {
            text = "♛ SOMAR VIP\nGENTS SALON"
            textSize = 23f
            typeface = Typeface.create("serif", Typeface.BOLD)
            setTextColor(gold)
            gravity = Gravity.CENTER
            setPadding(0, dp(10), 0, dp(18))
        })

        val actions = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }

        actions.addView(
            btn("＋ إضافة عميل") { addCustomer() },
            weight()
        )

        actions.addView(
            btn("▦ مسح QR") { scanQr() },
            weight()
        )

        root.addView(actions)

        val search = EditText(this).apply {
            hint = "ابحث بالاسم أو الهاتف أو العضوية"
            setHintTextColor(Color.LTGRAY)
            setTextColor(white)
            textSize = 14f
            setSingleLine()
            setPadding(dp(12), 0, dp(12), 0)
            setBackgroundColor(panel)
            setText(query)
        }

        root.addView(
            search,
            LinearLayout.LayoutParams(-1, dp(48)).apply {
                topMargin = dp(12)
                bottomMargin = dp(10)
            }
        )

        val list = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        root.addView(
            ScrollView(this).apply {
                isFillViewport = true
                addView(list)
            },
            LinearLayout.LayoutParams(-1, 0, 1f)
        )

        search.addTextChangedListener(
            SimpleTextWatcher {
                query = it
                fill(list, it)
            }
        )

        fill(list, query)

        root.addView(
            btn("⚙ إعدادات المكافآت") { settings() }
        )

        setContentView(root)
    }

    private fun fill(list: LinearLayout, q: String) {
        list.removeAllViews()

        val customers = db.allCustomers().filter {
            it.name.contains(q, true) ||
            it.phone.contains(q, true) ||
            it.code.contains(q, true)
        }

        if (customers.isEmpty()) {
            list.addView(TextView(this).apply {
                text = if (q.isBlank())
                    "لا يوجد عملاء بعد.\nأضف أول عميل للبدء."
                else "لا توجد نتائج للبحث."

                setTextColor(cream)
                textSize = 16f
                gravity = Gravity.CENTER
                setPadding(0, dp(35), 0, dp(35))
            })
        }

        customers.forEach { customer ->
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(13), dp(12), dp(13), dp(12))
                setBackgroundColor(panel)
            }

            card.addView(TextView(this).apply {
                text = customer.name
                textSize = 19f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(gold)
            })

            card.addView(TextView(this).apply {
                text = customer.phone.ifBlank { "لا يوجد رقم هاتف" }
                textSize = 13f
                setTextColor(cream)
                setPadding(0, dp(3), 0, dp(5))
            })

            card.addView(TextView(this).apply {
                text = customer.code
                textSize = 12f
                setTextColor(lightGold)
            })

            card.addView(stampView(customer.stamps, db.threshold()))

            val buttons = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
            }

            buttons.addView(
                small("＋ ختم") {
                    if (db.addStamp(customer.id) >= 0) {
                        toast("تم تسجيل الزيارة وإضافة ختم")
                    } else {
                        toast("تعذر إضافة الختم")
                    }
                    showHome()
                },
                weight()
            )

            buttons.addView(
                small("البطاقة") {
                    showCard(customer.id)
                },
                weight()
            )

            buttons.addView(
                small("المزيد") {
                    customerMenu(customer.id)
                },
                weight()
            )

            card.addView(buttons)

            list.addView(
                card,
                LinearLayout.LayoutParams(-1, -2).apply {
                    bottomMargin = dp(10)
                }
            )
        }
    }

    // عرض الأختام الدائرية
    private fun stampView(stamps: Int, threshold: Int): View {
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(12), 0, dp(12))
        }

        container.addView(TextView(this).apply {
            text = "أختام الولاء  $stamps / $threshold"
            setTextColor(cream)
            textSize = 13f
            gravity = Gravity.CENTER
        })

        val circles = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, dp(9), 0, dp(2))
        }

        val visibleCount = threshold.coerceIn(1, 20)

        for (i in 0 until visibleCount) {
            val filled = i < stamps

            val circle = TextView(this).apply {
                text = if (filled) "✓" else ""
                textSize = 13f
                gravity = Gravity.CENTER
                setTextColor(black)
                background = android.graphics.drawable.GradientDrawable().apply {
                    shape = android.graphics.drawable.GradientDrawable.OVAL
                    setColor(if (filled) gold else Color.TRANSPARENT)
                    setStroke(dp(1), gold)
                }
            }

            circles.addView(
                circle,
                LinearLayout.LayoutParams(dp(25), dp(25)).apply {
                    marginStart = dp(3)
                    marginEnd = dp(3)
                }
            )
        }

        container.addView(circles)

        if (threshold > 20) {
            container.addView(TextView(this).apply {
                text = "يتم عرض أول 20 ختمًا"
                textSize = 10f
                setTextColor(Color.LTGRAY)
                gravity = Gravity.CENTER
            })
        }

        return container
    }

    private fun customerMenu(id: Long) {
        val c = db.customer(id) ?: return

        val options = arrayOf(
            "عرض بطاقة VIP",
            "إضافة ختم",
            "حذف ختم واحد",
            "حذف جميع الأختام",
            "سجل الزيارات والمكافآت",
            "تعديل البيانات",
            "استبدال المكافأة",
            "حذف العميل"
        )

        AlertDialog.Builder(this)
            .setTitle(c.name)
            .setItems(options) { _, position ->
                when (position) {
                    0 -> showCard(id)
                    1 -> {
                        db.addStamp(id)
                        toast("تمت إضافة ختم")
                        showHome()
                    }
                    2 -> removeOneStamp(id)
                    3 -> clearAllStamps(id)
                    4 -> showHistory(id)
                    5 -> editCustomer(id)
                    6 -> redeemReward(id)
                    7 -> confirmDeleteCustomer(id)
                }
            }
            .show()
    }

    private fun removeOneStamp(id: Long) {
        AlertDialog.Builder(this)
            .setTitle("حذف ختم")
            .setMessage("هل تريد حذف ختم واحد من رصيد العميل؟")
            .setNegativeButton("إلغاء", null)
            .setPositiveButton("حذف") { _, _ ->
                if (db.removeStamp(id)) {
                    toast("تم حذف ختم واحد")
                } else {
                    toast("لا توجد أختام لحذفها")
                }
                showHome()
            }
            .show()
    }

    private fun clearAllStamps(id: Long) {
        AlertDialog.Builder(this)
            .setTitle("تصفير الأختام")
            .setMessage("هل أنت متأكد من حذف جميع أختام العميل؟")
            .setNegativeButton("إلغاء", null)
            .setPositiveButton("تأكيد الحذف") { _, _ ->
                if (db.clearStamps(id)) {
                    toast("تم حذف جميع الأختام")
                } else {
                    toast("لا توجد أختام لحذفها")
                }
                showHome()
            }
            .show()
    }

    private fun redeemReward(id: Long) {
        AlertDialog.Builder(this)
            .setTitle("استبدال المكافأة")
            .setMessage("هل تريد استبدال الأختام بالمكافأة؟")
            .setNegativeButton("إلغاء", null)
            .setPositiveButton("استبدال") { _, _ ->
                if (db.redeem(id, db.threshold())) {
                    toast("تم استبدال المكافأة بنجاح")
                } else {
                    toast("الأختام غير كافية لاستبدال المكافأة")
                }
                showHome()
            }
            .show()
    }

    private fun confirmDeleteCustomer(id: Long) {
        AlertDialog.Builder(this)
            .setTitle("حذف العميل")
            .setMessage("سيتم حذف العميل وسجل عملياته. هل أنت متأكد؟")
            .setNegativeButton("إلغاء", null)
            .setPositiveButton("حذف") { _, _ ->
                db.deleteCustomer(id)
                showHome()
                toast("تم حذف العميل")
            }
            .show()
    }

    // سجل الزيارات والمكافآت
    private fun showHistory(id: Long) {
        val c = db.customer(id) ?: return
        val events = db.history(id)

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(10), dp(16), dp(10))
            setBackgroundColor(black)
        }

        if (events.isEmpty()) {
            content.addView(TextView(this).apply {
                text = "لا يوجد سجل عمليات لهذا العميل."
                setTextColor(cream)
                gravity = Gravity.CENTER
                textSize = 15f
                setPadding(0, dp(25), 0, dp(25))
            })
        } else {
            events.forEach { event ->
                val title = when (event.type) {
                    "VISIT" -> "زيارة جديدة"
                    "STAMP_REMOVED" -> "حذف ختم"
                    "STAMPS_CLEARED" -> "تصفير الأختام"
                    "REWARD_REDEEMED" -> "استبدال مكافأة"
                    else -> event.type
                }

                val date = SimpleDateFormat(
                    "yyyy/MM/dd  HH:mm",
                    Locale.getDefault()
                ).format(Date(event.createdAt))

                content.addView(TextView(this).apply {
                    text = "$title\n$date\n${event.note}\nتغيير الأختام: ${event.stampChange}"
                    textSize = 13f
                    setTextColor(cream)
                    setPadding(dp(10), dp(10), dp(10), dp(10))
                    setBackgroundColor(panel)
                })

                content.addView(View(this).apply {
                    setBackgroundColor(black)
                }, LinearLayout.LayoutParams(-1, dp(5)))
            }
        }

        val scroll = ScrollView(this).apply {
            addView(content)
        }

        AlertDialog.Builder(this)
            .setTitle("سجل العميل: ${c.name}")
            .setView(scroll)
            .setPositiveButton("إغلاق", null)
            .show()
    }

    private fun addCustomer() {
        val name = EditText(this).apply {
            hint = "اسم العميل"
            setTextColor(white)
        }

        val phone = EditText(this).apply {
            hint = "رقم الهاتف"
            inputType = InputType.TYPE_CLASS_PHONE
            setTextColor(white)
        }

        val dialog = AlertDialog.Builder(this)
            .setTitle("إضافة عميل")
            .setView(form(name, phone))
            .setNegativeButton("إلغاء", null)
            .setPositiveButton("حفظ", null)
            .create()

        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener {
                    val customerName = name.text.toString().trim()

                    if (customerName.isBlank()) {
                        name.error = "أدخل اسم العميل"
                        return@setOnClickListener
                    }

                    try {
                        val id = db.addCustomer(
                            customerName,
                            phone.text.toString().trim()
                        )
                        dialog.dismiss()
                        showHome()
                        showCard(id)
                    } catch (e: Exception) {
                        toast("تعذرت إضافة العميل")
                    }
                }
        }

        dialog.show()
    }

    private fun editCustomer(id: Long) {
        val c = db.customer(id) ?: return

        val name = EditText(this).apply {
            hint = "اسم العميل"
            setText(c.name)
            setTextColor(white)
        }

        val phone = EditText(this).apply {
            hint = "رقم الهاتف"
            setText(c.phone)
            inputType = InputType.TYPE_CLASS_PHONE
            setTextColor(white)
        }

        val dialog = AlertDialog.Builder(this)
            .setTitle("تعديل بيانات العميل")
            .setView(form(name, phone))
            .setNegativeButton("إلغاء", null)
            .setPositiveButton("حفظ", null)
            .create()

        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener {
                    val customerName = name.text.toString().trim()

                    if (customerName.isBlank()) {
                        name.error = "أدخل اسم العميل"
                        return@setOnClickListener
                    }

                    db.updateCustomer(
                        id,
                        customerName,
                        phone.text.toString().trim()
                    )

                    dialog.dismiss()
                    showHome()
                    toast("تم تحديث البيانات")
                }
        }

        dialog.show()
    }

    // بطاقة VIP
    private fun showCard(id: Long) {
        val c = db.customer(id) ?: return

        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(15), dp(15), dp(15), dp(15))
            setBackgroundColor(black)
        }

        box.addView(TextView(this).apply {
            text = "♛ SOMAR GENTS SALON"
            textSize = 19f
            typeface = Typeface.create("serif", Typeface.BOLD)
            setTextColor(gold)
            gravity = Gravity.CENTER
        })

        box.addView(TextView(this).apply {
            text = "VIP"
            textSize = 38f
            setTextColor(gold)
            gravity = Gravity.CENTER
            setPadding(0, dp(8), 0, dp(5))
        })

        box.addView(TextView(this).apply {
            text = c.name
            textSize = 21f
            setTextColor(cream)
            gravity = Gravity.CENTER
        })

        box.addView(TextView(this).apply {
            text = "رقم العضوية: ${c.code}"
            textSize = 13f
            setTextColor(lightGold)
            gravity = Gravity.CENTER
            setPadding(0, dp(8), 0, dp(5))
        })

        box.addView(stampView(c.stamps, db.threshold()))

        box.addView(
            ImageView(this).apply {
                setImageBitmap(qr(c.code, 500))
                setPadding(dp(8), dp(8), dp(8), dp(8))
                setBackgroundColor(white)
            },
            LinearLayout.LayoutParams(dp(170), dp(170))
        )

        box.addView(btn("مشاركة بطاقة VIP بالصورة") {
            shareVipCard(c.id)
        })

        box.addView(btn("سجل الزيارات والمكافآت") {
            showHistory(c.id)
        })

        val scroll = ScrollView(this).apply {
            addView(box)
        }

        AlertDialog.Builder(this)
            .setTitle("بطاقة VIP")
            .setView(scroll)
            .setPositiveButton("إغلاق", null)
            .show()
    }

    // مشاركة بطاقة PNG
    private fun shareVipCard(id: Long) {
        val c = db.customer(id) ?: return

        try {
            val bitmap = createVipCard(
                c.name,
                c.phone,
                c.code,
                c.stamps,
                db.threshold()
            )

            val directory = File(cacheDir, "somar_vip")

            if (!directory.exists() && !directory.mkdirs()) {
                throw IllegalStateException("تعذر إنشاء مجلد البطاقة")
            }

            val safeCode = c.code.replace(
                Regex("[^A-Za-z0-9_-]"),
                "_"
            )

            val file = File(directory, "VIP_$safeCode.png")

            FileOutputStream(file).use { output ->
                if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)) {
                    throw IllegalStateException("تعذر حفظ صورة البطاقة")
                }
                output.flush()
            }

            bitmap.recycle()

            val uri: Uri = FileProvider.getUriForFile(
                this,
                "$packageName.fileprovider",
                file
            )

            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "SOMAR VIP")
                putExtra(
                    Intent.EXTRA_TEXT,
                    "بطاقة العضوية VIP - SOMAR GENTS SALON"
                )
                clipData = android.content.ClipData.newUri(
                    contentResolver,
                    "VIP Card",
                    uri
                )
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }

            startActivity(
                Intent.createChooser(intent, "مشاركة بطاقة VIP")
            )

        } catch (e: Exception) {
            toast("تعذرت مشاركة البطاقة: ${e.localizedMessage}")
        }
    }

    // رسم البطاقة الاحترافية
    private fun createVipCard(
        name: String,
        phone: String,
        code: String,
        stamps: Int,
        threshold: Int
    ): Bitmap {

        val width = 1200
        val height = 750

        val bitmap = Bitmap.createBitmap(
            width,
            height,
            Bitmap.Config.ARGB_8888
        )

        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        canvas.drawColor(Color.rgb(12, 12, 14))

        // إطار البطاقة
        paint.color = gold
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 8f

        canvas.drawRoundRect(
            RectF(15f, 15f, 1185f, 735f),
            35f, 35f, paint
        )

        paint.strokeWidth = 2f
        canvas.drawRoundRect(
            RectF(30f, 30f, 1170f, 720f),
            28f, 28f, paint
        )

        paint.style = Paint.Style.FILL

        // التاج
        val crown = Path().apply {
            moveTo(520f, 105f)
            lineTo(490f, 45f)
            lineTo(565f, 82f)
            lineTo(600f, 28f)
            lineTo(635f, 82f)
            lineTo(710f, 45f)
            lineTo(680f, 105f)
            close()
        }

        paint.color = gold
        canvas.drawPath(crown, paint)
        canvas.drawRect(520f, 105f, 680f, 119f, paint)

        // اسم الصالون
        paint.textAlign = Paint.Align.CENTER
        paint.typeface = Typeface.create("serif", Typeface.BOLD)
        paint.color = gold
        paint.textSize = 76f
        canvas.drawText("SOMAR", 600f, 205f, paint)

        paint.textSize = 32f
        canvas.drawText("GENTS SALON", 600f, 250f, paint)

        paint.textSize = 54f
        canvas.drawText("VIP", 600f, 320f, paint)

        paint.textSize = 25f
        canvas.drawText("بطاقة عضوية مميزة", 600f, 360f, paint)

        // QR
        val qrBitmap = qr(code, 330)

        paint.color = white
        canvas.drawRoundRect(
            RectF(85f, 280f, 455f, 650f),
            18f, 18f, paint
        )

        canvas.drawBitmap(
            qrBitmap,
            null,
            RectF(105f, 300f, 435f, 630f),
            paint
        )

        qrBitmap.recycle()

        paint.color = gold
        paint.textSize = 25f
        paint.textAlign = Paint.Align.CENTER
        canvas.drawText("SCAN ME", 270f, 685f, paint)

        // الفاصل
        paint.strokeWidth = 3f
        canvas.drawLine(500f, 385f, 1120f, 385f, paint)

        // بيانات العميل
        paint.textAlign = Paint.Align.RIGHT
        paint.typeface = Typeface.DEFAULT_BOLD
        paint.textSize = 30f
        paint.color = gold

        val labels = arrayOf(
            "اسم العميل:",
            "رقم الهاتف:",
            "رقم العضوية:",
            "الأختام:"
        )

        val values = arrayOf(
            name.take(24),
            phone.take(24),
            code.take(24),
            "$stamps / $threshold"
        )

        val positions = floatArrayOf(440f, 515f, 590f, 665f)

        for (i in labels.indices) {
            canvas.drawText(labels[i], 1100f, positions[i], paint)
        }

        paint.color = white
        paint.typeface = Typeface.DEFAULT
        paint.textSize = 29f

        for (i in values.indices) {
            canvas.drawText(values[i], 820f, positions[i], paint)
        }

        // العبارة السفلية
        paint.textAlign = Paint.Align.CENTER
        paint.textSize = 22f
        paint.color = lightGold

        canvas.drawText(
            "YOUR LOYALTY - OUR PRIDE",
            800f,
            705f,
            paint
        )

        return bitmap
    }

    // ماسح QR
    private fun scanQr() {
        val options = GmsBarcodeScannerOptions.Builder()
            .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
            .enableAutoZoom()
            .build()

        val scanner = GmsBarcodeScanning.getClient(this, options)

        scanner.startScan()
            .addOnSuccessListener { barcode: Barcode ->
                val code = barcode.rawValue.orEmpty()

                if (code.isBlank()) {
                    toast("رمز QR غير صالح")
                    return@addOnSuccessListener
                }

                val c = db.findByCode(code)

                if (c == null) {
                    toast("لم يتم العثور على العميل")
                } else {
                    AlertDialog.Builder(this)
                        .setTitle(c.name)
                        .setMessage(
                            "الأختام الحالية: ${c.stamps}/${db.threshold()}"
                        )
                        .setNegativeButton("إغلاق", null)
                        .setPositiveButton("تسجيل زيارة + ختم") { _, _ ->
                            if (db.addStamp(c.id) >= 0) {
                                toast("تم تسجيل الزيارة وإضافة ختم")
                            } else {
                                toast("تعذر تسجيل الزيارة")
                            }
                            showHome()
                        }
                        .show()
                }
            }
            .addOnCanceledListener {
                toast("تم إلغاء المسح")
            }
            .addOnFailureListener {
                toast("تعذر فتح الماسح: ${it.localizedMessage}")
            }
    }

    private fun settings() {
        val input = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_NUMBER
            setText(db.threshold().toString())
        }

        AlertDialog.Builder(this)
            .setTitle("عدد الأختام للمكافأة")
            .setMessage("اختر رقماً من 1 إلى 100")
            .setView(input)
            .setNegativeButton("إلغاء", null)
            .setPositiveButton("حفظ") { _, _ ->
                val n = input.text.toString().toIntOrNull()

                if (n == null || n !in 1..100) {
                    toast("الرقم غير صالح")
                } else {
                    db.setThreshold(n)
                    showHome()
                    toast("تم حفظ الإعدادات")
                }
            }
            .show()
    }

    private fun qr(value: String, size: Int): Bitmap {
        val matrix = QRCodeWriter().encode(
            value,
            BarcodeFormat.QR_CODE,
            size,
            size
        )

        val pixels = IntArray(size * size)

        for (y in 0 until size) {
            for (x in 0 until size) {
                pixels[y * size + x] =
                    if (matrix[x, y]) Color.BLACK else Color.WHITE
            }
        }

        return Bitmap.createBitmap(
            pixels,
            size,
            size,
            Bitmap.Config.ARGB_8888
        )
    }

    private fun form(vararg views: View) =
        LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), 0)

            views.forEach {
                addView(
                    it,
                    LinearLayout.LayoutParams(-1, dp(52))
                )
            }
        }

    private fun btn(label: String, action: () -> Unit) =
        Button(this).apply {
            text = label
            textSize = 13f
            setTextColor(black)
            setBackgroundColor(gold)
            setOnClickListener { action() }
        }

    private fun small(label: String, action: () -> Unit) =
        Button(this).apply {
            text = label
            textSize = 11f
            setTextColor(gold)
            setBackgroundColor(Color.rgb(55, 55, 58))
            setOnClickListener { action() }
        }

    private fun weight() =
        LinearLayout.LayoutParams(0, dp(46), 1f).apply {
            setMargins(dp(2), 0, dp(2), 0)
        }

    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density).toInt()
    }

    private fun toast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    }
}
