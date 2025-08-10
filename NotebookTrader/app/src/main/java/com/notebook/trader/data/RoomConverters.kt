package com.notebook.trader.data

import androidx.room.TypeConverter

class RoomConverters {
    @TypeConverter
    fun fromProductType(value: ProductType?): String? = value?.name

    @TypeConverter
    fun toProductType(value: String?): ProductType? = value?.let { ProductType.valueOf(it) }
}
