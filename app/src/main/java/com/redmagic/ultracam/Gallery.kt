package com.redmagic.ultracam

import android.app.Activity
import android.app.Dialog
import android.content.ContentUris
import android.content.Intent
import android.graphics.Color
import android.graphics.ImageDecoder
import android.net.Uri
import android.provider.MediaStore
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import kotlin.math.max

class UltraGallery(private val activity: Activity) {

    private val photos = mutableListOf<Uri>()
    private var position = 0
    private var requestId = 0

    private lateinit var image: ImageView
    private lateinit var counter: TextView
    private lateinit var dialog: Dialog

    fun open() {
        Thread {
            val result = mutableListOf<Uri>()

            try {
                val collection =
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI

                val columns = arrayOf(
                    MediaStore.Images.Media._ID
                )

                val selection =
                    "${MediaStore.Images.Media.RELATIVE_PATH} = ?"

                val args = arrayOf(
                    "DCIM/RedMagicUltraCam/"
                )

                activity.contentResolver.query(
                    collection,
                    columns,
                    selection,
                    args,
                    "${MediaStore.Images.Media.DATE_ADDED} DESC, " +
                        "${MediaStore.Images.Media._ID} DESC"
                )?.use { cursor ->

                    val idColumn = cursor.getColumnIndexOrThrow(
                        MediaStore.Images.Media._ID
                    )

                    while (cursor.moveToNext()) {
                        val id = cursor.getLong(idColumn)

                        result.add(
                            ContentUris.withAppendedId(
                                collection,
                                id
                            )
                        )
                    }
                }

                activity.runOnUiThread {
                    if (!activity.isFinishing &&
                        !activity.isDestroyed
                    ) {
                        photos.clear()
                        photos.addAll(result)

                        if (photos.isEmpty()) {
                            message("Фотографий пока нет")
                        } else {
                            position = 0
                            showGallery()
                        }
                    }
                }

            } catch (e: Exception) {
                activity.runOnUiThread {
                    message("Ошибка открытия галереи")
                }
            }
        }.start()
    }

    private fun showGallery() {

        dialog = Dialog(
            activity,
            android.R.style.Theme_Black_NoTitleBar
        )

        val root = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.BLACK)
            fitsSystemWindows = true
        }

        counter = TextView(activity).apply {
            textSize = 17f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            setPadding(10, 28, 10, 28)
            setBackgroundColor(Color.rgb(35, 0, 8))
        }

        root.addView(counter)

        image = ImageView(activity).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            setBackgroundColor(Color.BLACK)
        }

        root.addView(
            image,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        )

        val navigation = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }

        navigation.addView(makeButton("◀") {
            if (position > 0) {
                position--
                loadPhoto()
            }
        })

        navigation.addView(makeButton("Отправить") {
            sharePhoto()
        })

        navigation.addView(makeButton("▶") {
            if (position < photos.size - 1) {
                position++
                loadPhoto()
            }
        })

        root.addView(navigation)

        val back = Button(activity).apply {
            text = "← ВЕРНУТЬСЯ К КАМЕРЕ"
            textSize = 15f
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.rgb(210, 0, 35))

            setOnClickListener {
                dialog.dismiss()
            }
        }

        root.addView(back)

        dialog.setContentView(root)

        dialog.setOnDismissListener {
            requestId++
            image.setImageDrawable(null)
        }

        dialog.show()

        dialog.window?.setLayout(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )

        loadPhoto()
    }

    private fun loadPhoto() {

        val uri = photos[position]
        val currentRequest = ++requestId

        counter.text =
            "ULTRACAM  |  ${position + 1} / ${photos.size}"

        image.setImageDrawable(null)
        image.scaleX = 1f
        image.scaleY = 1f

        image.setOnClickListener {
            val zoom = if (image.scaleX > 1f) 1f else 2f

            image.animate()
                .scaleX(zoom)
                .scaleY(zoom)
                .setDuration(180)
                .start()
        }

        Thread {
            try {
                val source = ImageDecoder.createSource(
                    activity.contentResolver,
                    uri
                )

                val bitmap = ImageDecoder.decodeBitmap(
                    source
                ) { decoder, info, _ ->

                    val width = info.size.width
                    val height = info.size.height
                    val longest = max(width, height)

                    if (longest > 2560) {
                        val ratio = 2560f / longest

                        decoder.setTargetSize(
                            max(1, (width * ratio).toInt()),
                            max(1, (height * ratio).toInt())
                        )
                    }
                }

                activity.runOnUiThread {
                    if (currentRequest == requestId &&
                        dialog.isShowing
                    ) {
                        image.setImageBitmap(bitmap)
                    }
                }

            } catch (e: Exception) {
                activity.runOnUiThread {
                    if (currentRequest == requestId) {
                        message("Не удалось открыть фото")
                    }
                }
            }
        }.start()
    }

    private fun sharePhoto() {
        try {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "image/jpeg"
                putExtra(Intent.EXTRA_STREAM, photos[position])
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }

            activity.startActivity(
                Intent.createChooser(
                    intent,
                    "Отправить фотографию"
                )
            )

        } catch (e: Exception) {
            message("Не удалось отправить фотографию")
        }
    }

    private fun makeButton(
        label: String,
        action: () -> Unit
    ): Button {

        return Button(activity).apply {
            text = label
            textSize = 14f
            isAllCaps = false

            setTextColor(Color.WHITE)
            setBackgroundColor(Color.rgb(30, 30, 30))

            layoutParams = LinearLayout.LayoutParams(
                0,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                1f
            )

            setOnClickListener {
                action()
            }
        }
    }

    private fun message(text: String) {
        Toast.makeText(
            activity,
            text,
            Toast.LENGTH_SHORT
        ).show()
    }
}
