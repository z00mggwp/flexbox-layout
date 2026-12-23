/*
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.google.android.flexbox.test

import android.content.Context
import android.graphics.drawable.ColorDrawable
import android.util.Log
import android.view.View
import android.view.View.MeasureSpec
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.recyclerview.widget.DefaultItemAnimator
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.MediumTest
import androidx.test.rule.ActivityTestRule
import com.google.android.flexbox.AlignContent
import com.google.android.flexbox.FlexDirection
import com.google.android.flexbox.FlexWrap
import com.google.android.flexbox.FlexboxLayout
import com.google.android.flexbox.FlexboxLayoutManager
import com.google.android.flexbox.JustifyContent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Random

/**
 * One test for each problem that was reported at google/flexbox-layout and never solved there.
 * All sizes are pixels.
 */
@MediumTest
@RunWith(AndroidJUnit4::class)
class ReportedProblemsTest {

    @get:Rule
    var activityRule = ActivityTestRule(FlexboxTestActivity::class.java)

    private class Item(val width: Int, val height: Int, val gone: Boolean = false,
                       val top: Int = 0, val bottom: Int = 0)

    /** Like most adapters, it does not know anything about the layout manager. */
    private class Items(val list: MutableList<Item>) : RecyclerView.Adapter<Items.Holder>() {
        class Holder(view: View) : RecyclerView.ViewHolder(view)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) = Holder(View(parent.context).apply {
            layoutParams = FlexboxLayoutManager.LayoutParams(0, 0)
        })

        override fun onBindViewHolder(holder: Holder, position: Int) {
            val item = list[position]
            holder.itemView.visibility = if (item.gone) View.GONE else View.VISIBLE
            (holder.itemView.layoutParams as ViewGroup.MarginLayoutParams).apply {
                width = item.width
                height = item.height
                topMargin = item.top
                bottomMargin = item.bottom
            }
        }

        override fun getItemCount() = list.size
    }

    private fun ui(what: (Context) -> Unit) {
        var problem: Throwable? = null
        activityRule.runOnUiThread {
            try {
                what(activityRule.activity)
            } catch (e: Throwable) {
                problem = e
            } finally {
                // Otherwise the next layout pass of the activity crashes the whole test run
                activityRule.activity.setContentView(View(activityRule.activity))
            }
        }
        problem?.let { throw it }
    }

    private fun RecyclerView.settle(width: Int = 300, height: Int = 300) {
        measure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY))
        layout(0, 0, width, height)
    }

    private fun attach(context: Context, manager: RecyclerView.LayoutManager, items: List<Item>): RecyclerView {
        val recycler = RecyclerView(context)
        recycler.itemAnimator = null
        recycler.layoutManager = manager
        recycler.adapter = Items(items.toMutableList())
        activityRule.activity.setContentView(FrameLayout(context).apply {
            addView(recycler, FrameLayout.LayoutParams(300, 300))
        })
        recycler.settle()
        return recycler
    }

    /** #452 */
    @Test
    fun firstItemGone() = ui {
        val recycler = attach(it, FlexboxLayoutManager(it),
                List(30) { i -> Item(100, 100, gone = i % 10 == 0) })
        recycler.adapter!!.notifyItemChanged(0)
        recycler.settle()
        recycler.scrollBy(0, 500)
        recycler.adapter!!.notifyItemChanged(10)
        recycler.settle()
        recycler.scrollToPosition(20)
        recycler.settle()
    }

    /** #614 */
    @Test
    fun marginsInColumns() = ui {
        val manager = FlexboxLayoutManager(it, FlexDirection.COLUMN, FlexWrap.WRAP)
        attach(it, manager, listOf(Item(50, 50, top = 20), Item(50, 50), Item(50, 50, bottom = 30), Item(50, 50)))
        assertEquals(listOf(20, 70, 120, 200), List(4) { i -> manager.findViewByPosition(i)!!.top })
    }

    /** #614, from the bottom */
    @Test
    fun marginsInReversedColumns() = ui {
        val manager = FlexboxLayoutManager(it, FlexDirection.COLUMN_REVERSE, FlexWrap.WRAP)
        attach(it, manager, listOf(Item(50, 50, top = 20), Item(50, 50), Item(50, 50, bottom = 30), Item(50, 50)))
        assertEquals(listOf(300, 230, 150, 100), List(4) { i -> manager.findViewByPosition(i)!!.bottom })
    }

    /** #454, #568: the views were made for another layout manager */
    @Test
    fun viewsOfAnotherLayoutManager() = ui {
        val recycler = RecyclerView(it)
        recycler.layoutManager = LinearLayoutManager(it)
        val views = List(3) { _ -> View(activityRule.activity).apply { layoutParams = RecyclerView.LayoutParams(100, 40) } }
        recycler.adapter = object : RecyclerView.Adapter<Items.Holder>() {
            override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) = Items.Holder(views[viewType])
            override fun getItemViewType(position: Int) = position
            override fun onBindViewHolder(holder: Items.Holder, position: Int) = Unit
            override fun getItemCount() = 3
        }
        recycler.settle()
        assertEquals(40, views[1].top)
        recycler.layoutManager = FlexboxLayoutManager(it)
        recycler.settle()
        assertEquals(listOf(0, 100, 200), views.map { v -> v.left })
        assertEquals(listOf(40, 40, 40), views.map { v -> v.height })
    }

    /** #474, #612: scrolling a view without a parent */
    @Test
    fun withoutParent() = ui {
        for (direction in listOf(FlexDirection.ROW, FlexDirection.COLUMN)) {
            val recycler = RecyclerView(it)
            recycler.layoutDirection = View.LAYOUT_DIRECTION_RTL
            recycler.layoutManager = FlexboxLayoutManager(it, direction)
            recycler.adapter = Items(MutableList(50) { Item(100, 100) })
            recycler.settle()
            recycler.scrollBy(-150, 150)
            recycler.scrollBy(150, -150)
            recycler.scrollToPosition(30)
            recycler.settle()
        }
    }

    /** #562 */
    @Test
    fun minimumSizeOfTheContainer() = ui {
        val flexbox = FlexboxLayout(it)
        flexbox.minimumWidth = 400
        flexbox.minimumHeight = 500
        flexbox.addView(View(it), FlexboxLayout.LayoutParams(50, 60))
        val free = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED)
        flexbox.measure(free, free)
        assertEquals(listOf(400, 500), listOf(flexbox.measuredWidth, flexbox.measuredHeight))
        val atMost = MeasureSpec.makeMeasureSpec(450, MeasureSpec.AT_MOST)
        flexbox.measure(atMost, atMost)
        assertEquals(listOf(400, 450), listOf(flexbox.measuredWidth, flexbox.measuredHeight))
    }

    /** PR #639 */
    @Test
    fun shrinkNotBelowZero() = ui {
        for (direction in listOf(FlexDirection.ROW, FlexDirection.COLUMN)) {
            val flexbox = FlexboxLayout(it)
            flexbox.flexDirection = direction
            for ((size, shrink) in listOf(10 to 5f, 1000 to 1f, 1000 to 1f)) {
                flexbox.addView(View(it), FlexboxLayout.LayoutParams(size, size).apply { flexShrink = shrink })
            }
            val spec = MeasureSpec.makeMeasureSpec(300, MeasureSpec.EXACTLY)
            flexbox.measure(spec, spec)
            flexbox.layout(0, 0, 300, 300)
            val sizes = List(3) { i -> flexbox.getChildAt(i).let { c -> if (direction == FlexDirection.ROW) c.width else c.height } }
            assertEquals("$sizes", 0, sizes[0])
            assertEquals("$sizes", 300, sizes.sum())
        }
    }

    private fun flexbox(context: Context, direction: Int, sizes: List<Int>, setUp: FlexboxLayout.() -> Unit) =
            FlexboxLayout(context).apply {
                flexDirection = direction
                flexWrap = FlexWrap.WRAP
                setUp()
                for (size in sizes) addView(View(context).apply { if (size == 0) visibility = View.GONE },
                        FlexboxLayout.LayoutParams(size, size))
            }

    private fun FlexboxLayout.places(width: Int, height: Int = -1): List<Pair<Int, Int>> {
        measure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY), if (height < 0)
            MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED) else MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY))
        layout(0, 0, measuredWidth, measuredHeight)
        return (0 until childCount).map { getChildAt(it) }.filter { it.visibility != View.GONE }.map { it.left to it.top }
    }

    /** The lines after the visible ones were used again, although their items were gone */
    @Test
    fun jumpAfterRemovingInvisibleItems() = ui {
        for (direction in listOf(FlexDirection.ROW, FlexDirection.COLUMN)) for (everything in listOf(false, true)) {
            val manager = FlexboxLayoutManager(it, direction)
            val recycler = attach(it, manager, List(100) { Item(100, 100) })
            recycler.scrollToPosition(99)
            recycler.settle()
            recycler.scrollToPosition(0)
            recycler.settle()
            val adapter = recycler.adapter as Items
            repeat(68) { adapter.list.removeAt(20) }
            if (everything) adapter.notifyDataSetChanged() else adapter.notifyItemRangeRemoved(20, 68)
            recycler.scrollToPosition(31)
            recycler.settle()
            assertEquals(31, manager.findLastVisibleItemPosition())
            assertTrue(manager.findFirstVisibleItemPosition() in 20..26)
        }
    }

    /** #379, #628: views that were only measured have to be given back */
    @Test
    fun viewsAreUsedAgain() = ui {
        var made = 0
        val recycler = RecyclerView(it)
        recycler.layoutManager = FlexboxLayoutManager(it)
        recycler.adapter = object : RecyclerView.Adapter<Items.Holder>() {
            override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) = Items.Holder(View(parent.context).apply {
                made++
                layoutParams = FlexboxLayoutManager.LayoutParams(100, 100)
            })
            override fun onBindViewHolder(holder: Items.Holder, position: Int) = Unit
            override fun getItemCount() = 1000
        }
        recycler.recycledViewPool.setMaxRecycledViews(0, 30)
        recycler.settle()
        repeat(100) { _ -> recycler.scrollBy(0, 90) }
        repeat(50) { _ -> recycler.scrollBy(0, -90) }
        // 9 to 12 are visible. The rest is what RecyclerView keeps
        assertTrue("$made views for 12 places", made < 40)
        val before = made
        repeat(20) { _ ->
            recycler.requestLayout()
            recycler.settle()
        }
        assertTrue("${made - before} new views for the same picture", made - before < 5)
    }

    /** #525: in every line but the first, the divider was not part of the decision to wrap */
    @Test
    fun dividersDoNotPushItemsOut() = ui {
        val wide = object : ColorDrawable() {
            override fun getIntrinsicWidth() = 30
            override fun getIntrinsicHeight() = 0
        }
        val flexbox = flexbox(it, FlexDirection.ROW, List(6) { 100 }) {
            setDividerDrawableVertical(wide)
            setShowDividerVertical(FlexboxLayout.SHOW_DIVIDER_MIDDLE)
        }
        assertEquals(listOf(0 to 0, 130 to 0, 0 to 100, 130 to 100, 0 to 200, 130 to 200), flexbox.places(320))
    }

    /** #493, #608 */
    @Test
    fun gap() = ui {
        val row = flexbox(it, FlexDirection.ROW, listOf(100, 100, 100, 0, 100, 0, 100)) { setGap(7, 20) }
        assertEquals(listOf(0 to 0, 120 to 0, 0 to 107, 120 to 107, 0 to 214), row.places(320))
        assertEquals(314, row.measuredHeight)
        assertEquals("fits exactly", 3, row.places(340).count { p -> p.second == 0 })
        row.flexDirection = FlexDirection.ROW_REVERSE
        assertEquals(listOf(220 to 0, 100 to 0), row.places(320).take(2))
        row.flexDirection = FlexDirection.ROW
        row.justifyContent = JustifyContent.FLEX_END
        assertEquals(listOf(100 to 0, 220 to 0), row.places(320).take(2))
        row.alignContent = AlignContent.FLEX_END
        assertEquals(listOf(186, 293, 400), row.places(320, 500).map { p -> p.second }.distinct())
        val column = flexbox(it, FlexDirection.COLUMN, List(3) { 100 }) { setGap(20, 7) }
        assertEquals(listOf(0 to 0, 0 to 120, 107 to 0), column.places(320, 320))
    }

    @Test
    fun gapAndGrow() = ui {
        val row = flexbox(it, FlexDirection.ROW, List(3) { 50 }) { setGap(0, 30) }
        for (i in 0 until 3) (row.getChildAt(i).layoutParams as FlexboxLayout.LayoutParams).flexGrow = 1f
        assertEquals(listOf(0, 130, 260), row.places(360).map { p -> p.first })
        assertEquals(360, row.getChildAt(2).right)
    }

    /** #515 */
    @Test
    fun maxItemsPerLine() = ui {
        val row = flexbox(it, FlexDirection.ROW, listOf(50, 0, 50, 50, 50, 50)) { maxItemsPerLine = 2 }
        val expected = listOf(0 to 0, 50 to 0, 0 to 50, 50 to 50, 0 to 100)
        assertEquals(expected, row.places(1000))
        row.maxLine = 2
        assertEquals("the last line takes the rest", listOf(0, 0, 50, 50, 50), row.places(1000).map { p -> p.second })
        val manager = FlexboxLayoutManager(it)
        val recycler = attach(it, manager, listOf(Item(50, 50), Item(50, 50, gone = true)) + List(4) { Item(50, 50) })
        manager.maxItemsPerLine = 2
        recycler.settle()
        assertEquals(expected, listOf(0, 2, 3, 4, 5).map { i -> manager.findViewByPosition(i)!!.let { v -> v.left to v.top } })
    }

    /**
     * #363, #586, #630 and others: "length=10; index=-1" and "Index: 18, Size: 18".
     * Does what apps do, in every order, and collects the crashes.
     */
    @Test
    fun randomChanges() {
        val problems = sortedMapOf<String, Int>()
        for (seed in 0L until 300L) ui { context ->
            val random = Random(seed)
            val done = ArrayDeque<String>()
            try {
                val manager = FlexboxLayoutManager(context, listOf(FlexDirection.ROW, FlexDirection.ROW,
                        FlexDirection.COLUMN, FlexDirection.ROW_REVERSE)[random.nextInt(4)])
                fun item() = Item(20 + random.nextInt(200), 20 + random.nextInt(100), gone = random.nextInt(8) == 0)
                val recycler = attach(context, manager, List(random.nextInt(60)) { item() })
                if (random.nextBoolean()) recycler.itemAnimator = DefaultItemAnimator()
                val adapter = recycler.adapter as Items
                val list = adapter.list
                repeat(40) {
                    val at = if (list.isEmpty()) 0 else random.nextInt(list.size)
                    val many = 1 + random.nextInt(12)
                    val step = random.nextInt(11)
                    done.addLast("$step($at,$many,${list.size})")
                    if (done.size > 6) done.removeFirst()
                    when (step) {
                        0 -> { list.addAll(at, List(many) { item() }); adapter.notifyItemRangeInserted(at, many) }
                        1 -> { val n = minOf(many, list.size - at); repeat(n) { list.removeAt(at) }; adapter.notifyItemRangeRemoved(at, n) }
                        2 -> if (list.isNotEmpty()) { list[at] = item(); adapter.notifyItemChanged(at) }
                        3 -> { list.clear(); list.addAll(List(random.nextInt(40)) { item() }); adapter.notifyDataSetChanged() }
                        4 -> if (list.size > 1) { val to = random.nextInt(list.size); list.add(to, list.removeAt(at)); adapter.notifyItemMoved(at, to) }
                        5 -> if (list.isNotEmpty()) recycler.scrollToPosition(at)
                        6 -> recycler.settle(200 + random.nextInt(200), 200 + random.nextInt(200))
                        7 -> { recycler.computeVerticalScrollOffset(); recycler.computeVerticalScrollRange(); recycler.computeHorizontalScrollExtent() }
                        else -> { val by = random.nextInt(800) - 400; recycler.scrollBy(by, by) }
                    }
                    if (random.nextInt(3) > 0) recycler.settle()
                    manager.findFirstVisibleItemPosition()
                    manager.findLastCompletelyVisibleItemPosition()
                }
            } catch (e: Exception) {
                val where = e.stackTrace.filter { f -> f.className.startsWith("com.google.android.flexbox.Flex") }
                        .take(2).joinToString(" < ") { f -> "${f.methodName}:${f.lineNumber}" }
                val key = "${e.javaClass.simpleName} at $where"
                problems[key] = (problems[key] ?: 0) + 1
                Log.i("RandomChanges", "seed $seed after $done: ${e.message}")
            }
        }
        assertEquals("", problems.map { p -> "${p.value}x ${p.key}" }.joinToString("; "))
    }
}
