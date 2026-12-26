package com.n0wa.gesundme.data.backup

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.math.BigDecimal

/**
 * Test-only Draft 2020-12 subset interpreter for the backup schema.
 *
 * Supported keywords: type, required, properties, additionalProperties, const,
 * enum, minimum, maximum, exclusiveMinimum, items, $ref, and $defs.
 */
class BackupJsonSchemaChecker private constructor(private val schema: JsonObject) {
    val draft: String = schema.getValue("\$schema").jsonPrimitive.content

    fun propertyNames(path: String): List<String> = resolved(schemaAt(path)).getValue("properties").jsonObject.keys.toList()

    fun requiredNames(path: String): List<String> =
        resolved(schemaAt(path))["required"]?.jsonArray?.map { it.jsonPrimitive.content }.orEmpty()

    fun validate(instanceJson: String): List<String> {
        val instance = Json.parseToJsonElement(instanceJson)
        val errors = mutableListOf<String>()
        validateValue(schema, instance, "$", errors)
        return errors
    }

    private fun schemaAt(path: String): JsonObject {
        if (path.isEmpty()) {
            return schema
        }
        var current = schema
        path.split('.').forEach { segment ->
            val properties = resolved(current).getValue("properties").jsonObject
            current = if (segment.endsWith("[]")) {
                val arraySchema = resolved(properties.getValue(segment.removeSuffix("[]")).jsonObject)
                resolved(arraySchema.getValue("items").jsonObject)
            } else {
                properties.getValue(segment).jsonObject
            }
        }
        return current
    }

    private fun validateValue(schemaNode: JsonObject, instance: JsonElement, path: String, errors: MutableList<String>) {
        val node = resolved(schemaNode)
        node["\$ref"]?.let { return }

        val expectedType = node["type"]?.jsonPrimitive?.content
        if (expectedType != null && !matchesType(expectedType, instance)) {
            errors += "$path type"
            return
        }

        node["const"]?.let { expected ->
            if (instance != expected) {
                errors += "$path const"
            }
        }
        node["enum"]?.jsonArray?.let { allowed ->
            if (instance !in allowed) {
                errors += "$path enum"
            }
        }
        numericBound(node, instance, "minimum", path, errors) { value, bound -> value >= bound }
        numericBound(node, instance, "maximum", path, errors) { value, bound -> value <= bound }
        numericBound(node, instance, "exclusiveMinimum", path, errors) { value, bound -> value > bound }

        if (instance is JsonObject) {
            val required = node["required"]?.jsonArray?.map { it.jsonPrimitive.content }.orEmpty()
            required.filterNot(instance::containsKey).forEach { missing ->
                errors += "$path.$missing required"
            }
            val properties = node["properties"]?.jsonObject.orEmpty()
            properties.forEach { (name, propertySchema) ->
                instance[name]?.let { child ->
                    validateValue(propertySchema.jsonObject, child, "$path.$name", errors)
                }
            }
            if (node["additionalProperties"]?.jsonPrimitive?.booleanOrNull == false) {
                instance.keys.filterNot(properties::containsKey).forEach { extra ->
                    errors += "$path.$extra additionalProperties"
                }
            }
        }

        if (instance is JsonArray) {
            val itemSchema = node["items"]?.jsonObject ?: return
            instance.forEachIndexed { index, child ->
                validateValue(itemSchema, child, "$path[$index]", errors)
            }
        }
    }

    private fun resolved(node: JsonObject): JsonObject {
        val ref = node["\$ref"]?.jsonPrimitive?.content ?: return node
        require(ref.startsWith("#/\$defs/")) { "Unsupported schema ref $ref" }
        return schema.getValue("\$defs").jsonObject.getValue(ref.removePrefix("#/\$defs/")).jsonObject
    }

    private fun matchesType(expectedType: String, instance: JsonElement): Boolean = when (expectedType) {
        "object" -> instance is JsonObject
        "array" -> instance is JsonArray
        "string" -> instance is JsonPrimitive && instance.isString
        "boolean" -> instance is JsonPrimitive && !instance.isString && instance.booleanOrNull != null
        "integer" -> instance is JsonPrimitive && !instance.isString && isInteger(instance)
        "number" -> instance is JsonPrimitive && !instance.isString && instance.doubleOrNull?.isFinite() == true
        else -> instance !is JsonNull && false
    }

    private fun isInteger(instance: JsonPrimitive): Boolean {
        val number = instance.contentOrNull?.toBigDecimalOrNull() ?: return false
        return number.stripTrailingZeros().scale() <= 0
    }

    private fun numericBound(
        node: JsonObject,
        instance: JsonElement,
        keyword: String,
        path: String,
        errors: MutableList<String>,
        predicate: (BigDecimal, BigDecimal) -> Boolean,
    ) {
        val bound = node[keyword]?.jsonPrimitive?.content?.toBigDecimalOrNull() ?: return
        val value = (instance as? JsonPrimitive)?.takeUnless { it.isString }?.content?.toBigDecimalOrNull() ?: return
        if (!predicate(value, bound)) {
            errors += "$path $keyword"
        }
    }

    companion object {
        const val DRAFT_2020_12: String = "https://json-schema.org/draft/2020-12/schema"

        fun load(schemaFile: File): BackupJsonSchemaChecker =
            BackupJsonSchemaChecker(Json.parseToJsonElement(schemaFile.readText()).jsonObject)
    }
}
