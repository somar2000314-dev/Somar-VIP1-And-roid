package com.somar.vip

data class Customer(
    val id: Long,
    val name: String,
    val phone: String,
    val qrCode: String,
    val visits: Int,
    val stamps: Int,
    val rewards: Int
)
