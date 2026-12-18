package com.magiclocation.app.data

import com.magiclocation.app.model.GeoPoint
import com.magiclocation.app.model.LocationBookmark

object DemoLocations {
    val entries = listOf(
        LocationBookmark(-1, "北京 · 天安门", GeoPoint(39.908722, 116.397496)),
        LocationBookmark(-2, "上海 · 东方明珠", GeoPoint(31.239703, 121.499755)),
        LocationBookmark(-3, "广州 · 广州塔", GeoPoint(23.106470, 113.324461)),
        LocationBookmark(-4, "深圳 · 市民中心", GeoPoint(22.543096, 114.057865)),
        LocationBookmark(-5, "杭州 · 西湖", GeoPoint(30.243500, 120.150000)),
        LocationBookmark(-6, "成都 · 天府广场", GeoPoint(30.657419, 104.065841)),
        LocationBookmark(-7, "西安 · 钟楼", GeoPoint(34.261008, 108.942496)),
        LocationBookmark(-8, "重庆 · 解放碑", GeoPoint(29.557009, 106.576904)),
        LocationBookmark(-9, "香港 · 维多利亚港", GeoPoint(22.287916, 114.168747)),
        LocationBookmark(-10, "台北 · 101", GeoPoint(25.033964, 121.564468)),
        LocationBookmark(-11, "东京 · 东京站", GeoPoint(35.681236, 139.767125)),
        LocationBookmark(-12, "新加坡 · 滨海湾", GeoPoint(1.283333, 103.860833)),
        LocationBookmark(-13, "纽约 · 时代广场", GeoPoint(40.758000, -73.985500)),
        LocationBookmark(-14, "巴黎 · 埃菲尔铁塔", GeoPoint(48.858370, 2.294481))
    )
}
