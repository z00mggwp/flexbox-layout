# Changelog

The fork starts at 3.0.0 of google/flexbox-layout. For older versions see the
[releases of the original](https://github.com/google/flexbox-layout/releases).

## 3.1.0

Fixed in `FlexboxLayoutManager`:

- `ArrayIndexOutOfBoundsException` with index -1 for items without a line
- `IndexOutOfBoundsException` after items outside of the screen were removed
- "Tmp detached view should be removed from RecyclerView" at the end of an animation
- Views that were only measured are given back to `RecyclerView`
- `ClassCastException` with the layout parameters of another layout manager
- `NullPointerException` in `canScrollVertically()` without a parent
- Margins in columns

Fixed in both:

- Items do not shrink below zero, and the others share the rest
- Dividers are counted in every line

Fixed in `FlexboxLayout`:

- `android:minWidth` and `android:minHeight` of the container

New:

- `flexGap`, `flexRowGap`, `flexColumnGap` and `setGap()` for `FlexboxLayout`
- `maxItemsPerLine` for both

Changed:

- Android 5.0 (API 21) or newer, compile SDK 35
