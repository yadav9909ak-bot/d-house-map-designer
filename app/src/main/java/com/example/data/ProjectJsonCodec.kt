package com.example.data

import com.example.model.BuildingStyle
import com.example.model.CatalogObjectItem
import com.example.model.CatalogObjectType
import com.example.model.CeilingStyle
import com.example.model.DoorMaterial
import com.example.model.DoorStyle
import com.example.model.FloorMaterial
import com.example.model.FloorPlanData
import com.example.model.HouseProject
import com.example.model.IrregularConstraintType
import com.example.model.OpeningItem
import com.example.model.OpeningType
import com.example.model.PlotShapeMode
import com.example.model.PlotSpec
import com.example.model.RoofStyle
import com.example.model.RoomItem
import com.example.model.RoomType
import com.example.model.StairItem
import com.example.model.StairStyle
import com.example.model.WallMaterial
import com.example.model.WindowStyle
import org.json.JSONArray
import org.json.JSONObject

object ProjectJsonCodec {

    fun encode(project: HouseProject): String {
        val root = JSONObject()
        root.put("name", project.name)
        root.put("updatedAt", project.updatedAt)

        val plotObj = JSONObject().apply {
            put("shapeMode", project.plot.shapeMode.name)
            put("frontFt", project.plot.frontFt.toDouble())
            put("backFt", project.plot.backFt.toDouble())
            put("leftFt", project.plot.leftFt.toDouble())
            put("rightFt", project.plot.rightFt.toDouble())
            put("constraintType", project.plot.constraintType.name)
            put("diagonalAcFt", project.plot.diagonalAcFt.toDouble())
            put("cornerAngleADeg", project.plot.cornerAngleADeg.toDouble())
        }
        root.put("plot", plotObj)

        val styleObj = JSONObject().apply {
            put("wallHeightFt", project.style.wallHeightFt.toDouble())
            put("wallThicknessInches", project.style.wallThicknessInches.toDouble())
            put("exteriorWallColor", project.style.exteriorWallColor)
            put("interiorWallColor", project.style.interiorWallColor)
            put("roofColor", project.style.roofColor)
            put("floorSlabColor", project.style.floorSlabColor)
            put("trimColor", project.style.trimColor)
            put("roofStyle", project.style.roofStyle.name)
            put("wallMaterial", project.style.wallMaterial.name)
            put("floorMaterial", project.style.floorMaterial.name)
            put("ceilingStyle", project.style.ceilingStyle.name)
        }
        root.put("style", styleObj)

        val floorsArr = JSONArray()
        for (floor in project.floors) {
            val fObj = JSONObject()
            fObj.put("floorIndex", floor.floorIndex)

            val roomsArr = JSONArray()
            for (r in floor.rooms) {
                roomsArr.put(JSONObject().apply {
                    put("id", r.id)
                    put("type", r.type.name)
                    put("customName", r.customName)
                    put("xFt", r.xFt.toDouble())
                    put("yFt", r.yFt.toDouble())
                    put("widthFt", r.widthFt.toDouble())
                    put("lengthFt", r.lengthFt.toDouble())
                })
            }
            fObj.put("rooms", roomsArr)

            val openArr = JSONArray()
            for (o in floor.openings) {
                openArr.put(JSONObject().apply {
                    put("id", o.id)
                    put("type", o.type.name)
                    put("xFt", o.xFt.toDouble())
                    put("yFt", o.yFt.toDouble())
                    put("widthFt", o.widthFt.toDouble())
                    put("heightFt", o.heightFt.toDouble())
                    put("sillHeightFt", o.sillHeightFt.toDouble())
                    put("rotationDeg", o.rotationDeg)
                    put("doorStyle", o.doorStyle.name)
                    put("doorMaterial", o.doorMaterial.name)
                    put("windowStyle", o.windowStyle.name)
                    put("isOpen", o.isOpen)
                })
            }
            fObj.put("openings", openArr)

            val stairsArr = JSONArray()
            for (s in floor.stairs) {
                stairsArr.put(JSONObject().apply {
                    put("id", s.id)
                    put("xFt", s.xFt.toDouble())
                    put("yFt", s.yFt.toDouble())
                    put("widthFt", s.widthFt.toDouble())
                    put("lengthFt", s.lengthFt.toDouble())
                    put("rotationDeg", s.rotationDeg)
                    put("style", s.style.name)
                    put("hasHandrails", s.hasHandrails)
                })
            }
            fObj.put("stairs", stairsArr)

            val objectsArr = JSONArray()
            for (obj in floor.objects) {
                objectsArr.put(JSONObject().apply {
                    put("id", obj.id)
                    put("type", obj.type.name)
                    put("xFt", obj.xFt.toDouble())
                    put("yFt", obj.yFt.toDouble())
                    put("widthFt", obj.widthFt.toDouble())
                    put("depthFt", obj.depthFt.toDouble())
                    put("heightFt", obj.heightFt.toDouble())
                    put("elevationFt", obj.elevationFt.toDouble())
                    put("rotationDeg", obj.rotationDeg)
                })
            }
            fObj.put("objects", objectsArr)
            floorsArr.put(fObj)
        }
        root.put("floors", floorsArr)
        return root.toString()
    }

    fun decode(id: Long, jsonStr: String, fallbackName: String = "House Design"): HouseProject {
        return try {
            val root = JSONObject(jsonStr)
            val pObj = root.optJSONObject("plot")
            val plot = if (pObj != null) {
                PlotSpec(
                    shapeMode = enumOrDefault(pObj.optString("shapeMode"), PlotShapeMode.RECTANGULAR),
                    frontFt = pObj.optDouble("frontFt", 30.0).toFloat(),
                    backFt = pObj.optDouble("backFt", 30.0).toFloat(),
                    leftFt = pObj.optDouble("leftFt", 40.0).toFloat(),
                    rightFt = pObj.optDouble("rightFt", 40.0).toFloat(),
                    constraintType = enumOrDefault(pObj.optString("constraintType"), IrregularConstraintType.DIAGONAL),
                    diagonalAcFt = pObj.optDouble("diagonalAcFt", 50.0).toFloat(),
                    cornerAngleADeg = pObj.optDouble("cornerAngleADeg", 90.0).toFloat()
                )
            } else PlotSpec()

            val sObj = root.optJSONObject("style")
            val style = if (sObj != null) {
                BuildingStyle(
                    wallHeightFt = sObj.optDouble("wallHeightFt", 10.0).toFloat(),
                    wallThicknessInches = sObj.optDouble("wallThicknessInches", 9.0).toFloat(),
                    exteriorWallColor = sObj.optLong("exteriorWallColor", 0xFFF2ECE1),
                    interiorWallColor = sObj.optLong("interiorWallColor", 0xFFFAF8F5),
                    roofColor = sObj.optLong("roofColor", 0xFF8C4A32),
                    floorSlabColor = sObj.optLong("floorSlabColor", 0xFFD6CFC4),
                    trimColor = sObj.optLong("trimColor", 0xFF5C4033),
                    roofStyle = enumOrDefault(sObj.optString("roofStyle"), RoofStyle.FLAT_PARAPET),
                    wallMaterial = enumOrDefault(sObj.optString("wallMaterial"), WallMaterial.PLASTER_PAINT),
                    floorMaterial = enumOrDefault(sObj.optString("floorMaterial"), FloorMaterial.ITALIAN_MARBLE),
                    ceilingStyle = enumOrDefault(sObj.optString("ceilingStyle"), CeilingStyle.COFFERED_POP)
                )
            } else BuildingStyle()

            val floors = mutableListOf<FloorPlanData>()
            val floorsArr = root.optJSONArray("floors")
            if (floorsArr != null) {
                for (i in 0 until floorsArr.length()) {
                    val fObj = floorsArr.getJSONObject(i)
                    val rooms = mutableListOf<RoomItem>()
                    val rArr = fObj.optJSONArray("rooms")
                    if (rArr != null) {
                        for (rIdx in 0 until rArr.length()) {
                            val rObj = rArr.getJSONObject(rIdx)
                            rooms.add(
                                RoomItem(
                                    id = rObj.optString("id"),
                                    type = enumOrDefault(rObj.optString("type"), RoomType.BEDROOM),
                                    customName = rObj.optString("customName", ""),
                                    xFt = rObj.optDouble("xFt", 2.0).toFloat(),
                                    yFt = rObj.optDouble("yFt", 2.0).toFloat(),
                                    widthFt = rObj.optDouble("widthFt", 10.0).toFloat(),
                                    lengthFt = rObj.optDouble("lengthFt", 10.0).toFloat()
                                )
                            )
                        }
                    }

                    val openings = mutableListOf<OpeningItem>()
                    val oArr = fObj.optJSONArray("openings")
                    if (oArr != null) {
                        for (oIdx in 0 until oArr.length()) {
                            val oObj = oArr.getJSONObject(oIdx)
                            val oType = enumOrDefault(oObj.optString("type"), OpeningType.DOOR)
                            openings.add(
                                OpeningItem(
                                    id = oObj.optString("id"),
                                    type = oType,
                                    xFt = oObj.optDouble("xFt", 5.0).toFloat(),
                                    yFt = oObj.optDouble("yFt", 5.0).toFloat(),
                                    widthFt = oObj.optDouble("widthFt", if (oType == OpeningType.DOOR) 3.5 else 4.5).toFloat(),
                                    heightFt = oObj.optDouble("heightFt", if (oType == OpeningType.DOOR) 7.0 else 4.2).toFloat(),
                                    sillHeightFt = oObj.optDouble("sillHeightFt", if (oType == OpeningType.DOOR) 0.0 else 3.0).toFloat(),
                                    rotationDeg = oObj.optInt("rotationDeg", 0),
                                    doorStyle = enumOrDefault(oObj.optString("doorStyle"), DoorStyle.BEDROOM),
                                    doorMaterial = enumOrDefault(oObj.optString("doorMaterial"), DoorMaterial.WOOD),
                                    windowStyle = enumOrDefault(oObj.optString("windowStyle"), WindowStyle.SLIDING_WINDOW),
                                    isOpen = oObj.optBoolean("isOpen", false)
                                )
                            )
                        }
                    }

                    val stairs = mutableListOf<StairItem>()
                    val stArr = fObj.optJSONArray("stairs")
                    if (stArr != null) {
                        for (stIdx in 0 until stArr.length()) {
                            val stObj = stArr.getJSONObject(stIdx)
                            stairs.add(
                                StairItem(
                                    id = stObj.optString("id"),
                                    xFt = stObj.optDouble("xFt", 10.0).toFloat(),
                                    yFt = stObj.optDouble("yFt", 10.0).toFloat(),
                                    widthFt = stObj.optDouble("widthFt", 4.0).toFloat(),
                                    lengthFt = stObj.optDouble("lengthFt", 10.0).toFloat(),
                                    rotationDeg = stObj.optInt("rotationDeg", 0),
                                    style = enumOrDefault(stObj.optString("style"), StairStyle.STRAIGHT),
                                    hasHandrails = stObj.optBoolean("hasHandrails", true)
                                )
                            )
                        }
                    }

                    val objects = mutableListOf<CatalogObjectItem>()
                    val objArr = fObj.optJSONArray("objects")
                    if (objArr != null) {
                        for (objIdx in 0 until objArr.length()) {
                            val itemObj = objArr.getJSONObject(objIdx)
                            val cType = enumOrDefault(itemObj.optString("type"), CatalogObjectType.SOFA)
                            objects.add(
                                CatalogObjectItem(
                                    id = itemObj.optString("id"),
                                    type = cType,
                                    xFt = itemObj.optDouble("xFt", 10.0).toFloat(),
                                    yFt = itemObj.optDouble("yFt", 10.0).toFloat(),
                                    widthFt = itemObj.optDouble("widthFt", cType.defaultWidthFt.toDouble()).toFloat(),
                                    depthFt = itemObj.optDouble("depthFt", cType.defaultDepthFt.toDouble()).toFloat(),
                                    heightFt = itemObj.optDouble("heightFt", cType.defaultHeightFt.toDouble()).toFloat(),
                                    elevationFt = itemObj.optDouble("elevationFt", cType.defaultElevationFt.toDouble()).toFloat(),
                                    rotationDeg = itemObj.optInt("rotationDeg", 0)
                                )
                            )
                        }
                    }

                    floors.add(
                        FloorPlanData(
                            floorIndex = fObj.optInt("floorIndex", i),
                            rooms = rooms,
                            openings = openings,
                            stairs = stairs,
                            objects = objects
                        )
                    )
                }
            }

            HouseProject(
                id = id,
                name = root.optString("name", fallbackName),
                plot = plot,
                style = style,
                floors = if (floors.isEmpty()) listOf(FloorPlanData(0)) else floors,
                updatedAt = root.optLong("updatedAt", System.currentTimeMillis())
            )
        } catch (_: Exception) {
            HouseProject(id = id, name = fallbackName)
        }
    }

    private inline fun <reified T : Enum<T>> enumOrDefault(name: String, default: T): T =
        enumValues<T>().firstOrNull { it.name == name } ?: default
}
