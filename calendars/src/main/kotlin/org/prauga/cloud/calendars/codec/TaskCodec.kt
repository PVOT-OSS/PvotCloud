// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.calendars.codec

import org.prauga.cloud.calendars.ical.ICalComponent
import org.prauga.cloud.calendars.ical.ICalParameter
import org.prauga.cloud.calendars.ical.ICalProperty
import org.prauga.cloud.calendars.model.TaskRecord

private val TASK_PROPERTIES =
    setOf(
        "UID",
        "SUMMARY",
        "DESCRIPTION",
        "DUE",
        "DTSTART",
        "COMPLETED",
        "PERCENT-COMPLETE",
        "PRIORITY",
        "STATUS",
        "RRULE",
        "CATEGORIES",
    )

internal object TaskCodec {
    fun read(component: ICalComponent): TaskRecord {
        val children =
            component.components.map {
                it to if (it.name == "VALARM") AlarmCodec.read(it) else null
            }
        val parent =
            component.all("RELATED-TO").firstOrNull {
                (it.parameter("RELTYPE") ?: "PARENT") == "PARENT"
            }
        return TaskRecord(
            uid = component.property("UID")?.value.orEmpty(),
            summary = Values.text(component.property("SUMMARY")),
            description = Values.text(component.property("DESCRIPTION")),
            due = Values.date(component.property("DUE")),
            start = Values.date(component.property("DTSTART")),
            completed = Values.date(component.property("COMPLETED")),
            percentComplete = component.property("PERCENT-COMPLETE")?.value?.toIntOrNull(),
            priority = component.property("PRIORITY")?.value?.toIntOrNull(),
            status = component.property("STATUS")?.value,
            rrule = component.property("RRULE")?.value,
            categories = Values.categories(component.all("CATEGORIES")),
            parentUid = parent?.value,
            alarms = children.mapNotNull { it.second },
            unknownProperties =
                component.properties.filter { it.name !in TASK_PROPERTIES && it !== parent },
            unknownComponents = children.filter { it.second == null }.map { it.first },
        )
    }

    fun write(task: TaskRecord): ICalComponent {
        val properties =
            listOfNotNull(
                ICalProperty("UID", task.uid),
                Values.dateProperty("DTSTART", task.start),
                Values.dateProperty("DUE", task.due),
                Values.dateProperty("COMPLETED", task.completed),
                task.percentComplete?.let { ICalProperty("PERCENT-COMPLETE", it.toString()) },
                task.priority?.let { ICalProperty("PRIORITY", it.toString()) },
                Values.textProperty("SUMMARY", task.summary),
                Values.textProperty("DESCRIPTION", task.description),
                task.status?.let { ICalProperty("STATUS", it) },
                task.rrule?.let { ICalProperty("RRULE", it) },
                Values.categoriesProperty(task.categories),
                task.parentUid?.let {
                    ICalProperty(
                        name = "RELATED-TO",
                        value = it,
                        parameters = listOf(ICalParameter("RELTYPE", "PARENT")),
                    )
                },
            ) + task.unknownProperties
        return ICalComponent(
            name = "VTODO",
            properties = properties,
            components = task.alarms.map(AlarmCodec::write) + task.unknownComponents,
        )
    }
}
