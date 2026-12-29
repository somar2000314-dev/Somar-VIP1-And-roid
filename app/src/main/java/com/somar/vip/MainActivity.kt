
package com.somar.vip

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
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

class MainActivity : Activity() {

    private lateinit var db: DatabaseHelper
    private lateinit var root: LinearLayout
    private var query = ""

    private val black = Color.rgb(16, 16, 18)
    private val gold = Color.rgb(212, 175, 55)
    private val cream = Color.rgb(248, 244, 230)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        db = DatabaseHelper(this)
        showHome()
    }

    private fun showHome() {
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(16, 18, 16, 14)
            setBackgroundColor(black)
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }

        root.addView(TextView(this).apply {
            text = "SOMAR VIP\nنظام ولاء العملاء"
            textSize = 24f
            setTextColor(gold)
            gravity = Gravity.CENTER
            setPadding(4, 12, 4, 18)
        })

        val top = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }

        top.addView(btn("＋ إضافة عميل") {
            addCustomer()
        }, weight())

        top.addView(btn("▦ مسح QR") {
            scanQr()
        }, weight())

        root.addView(top)

        val search = EditText(this).apply {
            hint = "ابحث بالاسم أو الهاتف أو العضوية"
            setHintTextColor(Color.LTGRAY)
            setTextColor(Color.WHITE)
            textSize = 15f
            setSingleLine()
            setPadding(12, 6, 12, 6)
            setBackgroundColor(Color.rgb(45, 45, 48))
            setText(query)
        }

        root.addView(
            search,
            LinearLayout.LayoutParams(-1, dp(48)).apply {
                topMargin = dp(12)
                bottomMargin = dp(8)
            }
        )

        val list = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        root.addView(
            ScrollView(this).apply {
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

        root.addView(btn("⚙ إعدادات المكافآت") {
            settings()
        })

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
                    "لا يوجد عملاء بعد. أضف أول عميل."
                else
                    "لا توجد نتائج."

                setTextColor(cream)
                textSize = 16f
                gravity = Gravity.CENTER
                setPadding(8, 35, 8, 35)
            })
        }

        customers.forEach { c ->
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(12, 10, 12, 10)
                setBackgroundColor(Color.rgb(38, 38, 41))
            }

            card.addView(TextView(this).apply {
                text = "${c.name}  •  ${c.phone}"
                textSize = 17f
                setTextColor(gold)
            })

            card.addView(TextView(this).apply {
                text = "الأختام: ${c.stamps}/${db.threshold()}  |  ${c.code}"
                textSize = 12f
                setTextColor(cream)
                setPadding(0, 5, 0, 6)
            })

            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
            }

            row.addView(small("＋ ختم") {
                db.addStamp(c.id)
                showHome()
            }, weight())

            row.addView(small("البطاقة") {
                showCard(c.id)
            }, weight())

            row.addView(small("المزيد") {
                customerMenu(c.id)
            }, weight())

            card.addView(row)

            list.addView(
                card,
                LinearLayout.LayoutParams(-1, -2).apply {
                    bottomMargin = dp(8)
                }
            )
        }
    }

    private fun customerMenu(id: Long) {
        val c = db.customer(id) ?: return

        AlertDialog.Builder(this)
            .setTitle(c.name)
            .setItems(
                arrayOf(
                    "عرض بطاقة VIP",
                    "تعديل البيانات",
                    "استبدال المكافأة",
                    "حذف العميل"
                )
            ) { _, i ->
                when (i) {
                    0 -> showCard(id)

                    1 -> editCustomer(id)

                    2 -> {
                        val ok = db.redeem(id, db.threshold())

                        toast(
                            if (ok)
                                "تم استبدال المكافأة."
                            else
                                "الأختام غير كافية."
                        )

                        showHome()
                    }

                    3 -> {
                        AlertDialog.Builder(this)
                            .setMessage("هل تريد حذف العميل؟")
                            .setNegativeButton("إلغاء", null)
                            .setPositiveButton("حذف") { _, _ ->
                                db.deleteCustomer(id)
                                showHome()
                            }
                            .show()
                    }
                }
            }
            .show()
    }

    private fun addCustomer() {
        val name = EditText(this).apply {
            hint = "اسم العميل"
        }

        val phone = EditText(this).apply {
            hint = "رقم الهاتف"
            inputType = InputType.TYPE_CLASS_PHONE
        }

        AlertDialog.Builder(this)
            .setTitle("إضافة عميل")
            .setView(form(name, phone))
            .setNegativeButton("إلغاء", null)
            .setPositiveButton("حفظ") { _, _ ->
                if (name.text.isBlank()) {
                    toast("أدخل اسم العميل")
                } else {
                    val id = db.addCustomer(
                        name.text.toString().trim(),
                        phone.text.toString().trim()
                    )

                    showHome()
                    showCard(id)
                }
            }
            .show()
    }

    private fun editCustomer(id: Long) {
        val c = db.customer(id) ?: return

        val name = EditText(this).apply {
            hint = "اسم العميل"
            setText(c.name)
        }

        val phone = EditText(this).apply {
            hint = "رقم الهاتف"
            setText(c.phone)
            inputType = InputType.TYPE_CLASS_PHONE
        }

        AlertDialog.Builder(this)
            .setTitle("تعديل بيانات العميل")
            .setView(form(name, phone))
            .setNegativeButton("إلغاء", null)
            .setPositiveButton("حفظ") { _, _ ->
                if (name.text.isNotBlank()) {
                    db.updateCustomer(
                        id,
                        name.text.toString().trim(),
                        phone.text.toString().trim()
                    )
                } else {
                    toast("أدخل اسم العميل")
                }

                showHome()
            }
            .show()
    }

    // عرض بطاقة VIP
    private fun showCard(id: Long) {
        val c = db.customer(id) ?: return

        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(18, 18, 18, 18)
            setBackgroundColor(black)
        }

        box.addView(TextView(this).apply {
            text = "SOMAR GENTS SALON"
            textSize = 17f
            setTextColor(gold)
            gravity = Gravity.CENTER
        })

        box.addView(TextView(this).apply {
            text = "VIP"
            textSize = 36f
            setTextColor(gold)
            gravity = Gravity.CENTER
            setPadding(0, 8, 0, 3)
        })

        box.addView(TextView(this).apply {
            text = c.name
            textSize = 21f
            setTextColor(cream)
            gravity = Gravity.CENTER
        })

        box.addView(TextView(this).apply {
            text = "رقم العضوية: ${c.code}\nالأختام: ${c.stamps}/${db.threshold()}"
            textSize = 14f
            setTextColor(cream)
            gravity = Gravity.CENTER
            setPadding(0, 8, 0, 10)
        })

        box.addView(
            ImageView(this).apply {
                setImageBitmap(qr(c.code, 560))
                setPadding(8, 8, 8, 8)
                setBackgroundColor(Color.WHITE)
            },
            LinearLayout.LayoutParams(dp(190), dp(190))
        )

        box.addView(btn("مشاركة بطاقة VIP بالصورة") {
            shareVipCard(
                c.name,
                c.phone,
                c.code,
                c.stamps
            )
        })

        AlertDialog.Builder(this)
            .setTitle("بطاقة VIP")
            .setView(box)
            .setPositiveButton("إغلاق", null)
            .show()
    }

    // مشاركة بطاقة VIP كصورة PNG
    private fun shareVipCard(
        name: String,
        phone: String,
        code: String,
        stamps: Int
    ) {
        try {
            val bitmap = createVipCard(
                name = name,
                phone = phone,
                code = code,
                stamps = stamps,
                threshold = db.threshold()
            )

            val directory = File(cacheDir, "somar_vip")

            if (!directory.exists() && !directory.mkdirs()) {
                throw IllegalStateException("تعذر إنشاء مجلد البطاقة")
            }

            val safeCode = code.replace(
                Regex("[^A-Za-z0-9_-]"),
                "_"
            )

            val file = File(
                directory,
                "VIP_$safeCode.png"
            )

            FileOutputStream(file).use { output ->
                bitmap.compress(
                    Bitmap.CompressFormat.PNG,
                    100,
                    output
                )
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

                putExtra(
                    Intent.EXTRA_SUBJECT,
                    "SOMAR VIP"
                )

                putExtra(
                    Intent.EXTRA_TEXT,
                    "بطاقة العضوية VIP - SOMAR GENTS SALON"
                )

                clipData = android.content.ClipData.newUri(
                    contentResolver,
                    "VIP Card",
                    uri
                )

                addFlags(
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }

            startActivity(
                Intent.createChooser(
                    intent,
                    "مشاركة بطاقة VIP"
                )
            )

        } catch (e: Exception) {
            toast(
                "تعذرت مشاركة البطاقة: ${
                    e.localizedMessage ?: "خطأ غير معروف"
                }"
            )
        }
    }

    // إنشاء التصميم الأسود والذهبي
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

        val gold = Color.rgb(218, 175, 65)
        val lightGold = Color.rgb(255, 224, 145)
        val black = Color.rgb(12, 12, 14)
        val white = Color.WHITE

        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        // الخلفية
        canvas.drawColor(black)

        // الإطار الخارجي
        paint.color = gold
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 9f

        canvas.drawRoundRect(
            RectF(15f, 15f, 1185f, 735f),
            38f,
            38f,
            paint
        )

        paint.strokeWidth = 2f

        canvas.drawRoundRect(
            RectF(29f, 29f, 1171f, 721f),
            30f,
            30f,
            paint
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
        paint.color = gold
        paint.textAlign = Paint.Align.CENTER
        paint.typeface = Typeface.create(
            "serif",
            Typeface.BOLD
        )

        paint.textSize = 76f

        canvas.drawText(
            "SOMAR",
            600f,
            205f,
            paint
        )

        paint.textSize = 32f

        canvas.drawText(
            "GENTS SALON",
            600f,
            250f,
            paint
        )

        // عنوان VIP
        paint.textSize = 54f

        canvas.drawText(
            "VIP",
            600f,
            320f,
            paint
        )

        paint.textSize = 25f

        canvas.drawText(
            "بطاقة عضوية مميزة",
            600f,
            360f,
            paint
        )

        // QR حقيقي
        val qrBitmap = qr(code, 360)

        val qrRect = RectF(
            90f,
            275f,
            450f,
            635f
        )

        paint.color = white

        canvas.drawRoundRect(
            qrRect,
            18f,
            18f,
            paint
        )

        canvas.drawBitmap(
            qrBitmap,
            null,
            RectF(108f, 293f, 432f, 617f),
            paint
        )

        qrBitmap.recycle()

        paint.color = gold
        paint.textAlign = Paint.Align.CENTER
        paint.textSize = 25f
        paint.typeface = Typeface.DEFAULT_BOLD

        canvas.drawText(
            "SCAN ME",
            270f,
            675f,
            paint
        )

        // بيانات العميل
        paint.textAlign = Paint.Align.RIGHT
        paint.typeface = Typeface.create(
            "sans-serif",
            Typeface.BOLD
        )

        paint.textSize = 30f
        paint.color = gold

        canvas.drawText(
            "اسم العميل:",
            1090f,
            430f,
            paint
        )

        canvas.drawText(
            "رقم الهاتف:",
            1090f,
            505f,
            paint
        )

        canvas.drawText(
            "رقم العضوية:",
            1090f,
            580f,
            paint
        )

        canvas.drawText(
            "الأختام:",
            1090f,
            655f,
            paint
        )

        paint.color = white
        paint.textSize = 30f
        paint.typeface = Typeface.DEFAULT

        canvas.drawText(
            name.take(24),
            820f,
            430f,
            paint
        )

        canvas.drawText(
            phone.take(24),
            820f,
            505f,
            paint
        )

        canvas.drawText(
            code.take(24),
            820f,
            580f,
            paint
        )

        canvas.drawText(
            "$stamps / $threshold",
            820f,
            655f,
            paint
        )

        // الفاصل الذهبي
        paint.color = gold
        paint.strokeWidth = 3f

        canvas.drawLine(
            500f,
            385f,
            1120f,
            385f,
            paint
        )

        // العبارة السفلية
        paint.textAlign = Paint.Align.CENTER
        paint.textSize = 22f
        paint.color = lightGold

        canvas.drawText(
            "YOUR LOYALTY - OUR PRIDE",
            800f,
            700f,
            paint
        )

        return bitmap
    }

    // ماسح QR من Google
    private fun scanQr() {
        val options = GmsBarcodeScannerOptions.Builder()
            .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
            .enableAutoZoom()
            .build()

        val scanner = GmsBarcodeScanning.getClient(
            this,
            options
        )

        scanner.startScan()
            .addOnSuccessListener { barcode: Barcode ->

                val code = barcode.rawValue.orEmpty()

                if (code.isBlank()) {
                    toast("رمز QR فارغ أو غير صالح")
                    return@addOnSuccessListener
                }

                val c = db.findByCode(code)

                if (c == null) {
                    toast("لم يتم العثور على العميل لهذه البطاقة")
                } else {
                    AlertDialog.Builder(this)
                        .setTitle(c.name)
                        .setMessage(
                            "الأختام الحالية: ${c.stamps}/${db.threshold()}"
                        )
                        .setNegativeButton("إغلاق", null)
                        .setPositiveButton("تسجيل زيارة + ختم") { _, _ ->
                            db.addStamp(c.id)
                            showHome()
                            toast("تم تسجيل الزيارة")
                        }
                        .show()
                }
            }
            .addOnCanceledListener {
                toast("تم إلغاء المسح")
            }
            .addOnFailureListener { error ->
                toast(
                    "تعذر فتح الماسح: ${
                        error.localizedMessage ?: "خطأ غير معروف"
                    }"
                )
            }
    }

    // إعدادات المكافآت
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

    // إنشاء QR
    private fun qr(
        value: String,
        size: Int
    ): Bitmap {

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
                    if (matrix[x, y]) {
                        Color.BLACK
                    } else {
                        Color.WHITE
                    }
            }
        }

        return Bitmap.createBitmap(
            pixels,
            size,
            size,
            Bitmap.Config.ARGB_8888
        )
    }

    // نموذج الإدخال
    private fun form(vararg views: View) =
        LinearLayout(this).apply {

            orientation = LinearLayout.VERTICAL

            setPadding(
                dp(20),
                dp(8),
                dp(20),
                0
            )

            views.forEach {
                addView(
                    it,
                    LinearLayout.LayoutParams(
                        -1,
                        dp(52)
                    )
                )
            }
        }

    // زر رئيسي
    private fun btn(
        label: String,
        action: () -> Unit
    ) =
        Button(this).apply {

            text = label
            textSize = 13f
            setTextColor(black)
            setBackgroundColor(gold)

            setOnClickListener {
                action()
            }
        }

    // زر صغير
    private fun small(
        label: String,
        action: () -> Unit
    ) =
        Button(this).apply {

            text = label
            textSize = 11f
            setTextColor(gold)
            setBackgroundColor(
                Color.rgb(55, 55, 58)
            )

            setOnClickListener {
                action()
            }
        }

    private fun weight() =
        LinearLayout.LayoutParams(
            0,
            dp(46),
            1f
        ).apply {
            setMargins(
                dp(2),
                0,
                dp(2),
                0
            )
        }

    private fun dp(v: Int): Int {
        return (
            v * resources.displayMetrics.density
        ).toInt()
    }

    private fun toast(s: String) {
        Toast.makeText(
            this,
            s,
            Toast.LENGTH_LONG
        ).show()
    }
}
