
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
        .addOnFailureListener { error: Exception ->
            toast(
                "تعذر فتح الماسح: ${error.localizedMessage ?: "خطأ غير معروف"}"
            )
        }
}
