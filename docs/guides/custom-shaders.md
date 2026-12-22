# Your own shader

Write a shader once and run it on iOS and on Android 13 or newer.

## Behind an element

```kotlin
private val Stripes = ShaderSource(
    """
    uniform float2 size;
    uniform float phase;
    half4 main(float2 xy) {
        float v = 0.5 + 0.5 * sin((xy.x / size.x * 10.0 + phase) * 6.2832);
        return half4(v, v, v, 1.0);
    }
    """,
)

Box(Modifier.fillMaxSize().shaderBackground(Stripes, fallback = SolidColor(Color.Black)))
```

`fallback` is what Android 12 and older draw. It is required on purpose: about 1 in 5 Android phones will show it.

## Through an element

```kotlin
private val Wave = ShaderSource(
    """
    uniform shader content;
    uniform float phase;
    half4 main(float2 xy) {
        return content.eval(xy + float2(6.0 * sin(xy.y / 40.0 + phase * 6.2832), 0.0));
    }
    """,
)

Card(Modifier.shaderEffect(Wave, bleed = 6.dp)) { ... }
```

`bleed` is how far outside the element the shader may draw. Anything further out is cut off.

## Inputs

Declare any of these and Glint fills them in:

| Uniform | Meaning |
|---|---|
| `float2 size` | The size in pixels, including the bleed |
| `float phase` | From 0 to 1 once per `period`, then again |
| `float time` | The same in seconds |

Your own inputs go in the last lambda. It runs while drawing, so reading state there never recomposes:

```kotlin
Modifier.shaderBackground(Fire, fallback = Ember) {
    this["heat"] = heat.value
    this["tint"] = Color.Red
}
```

## Good to know

- Keep a `ShaderSource` in a top-level `val`. A new one makes the effect start over.
- A shader without `phase` and `time` is drawn once and asks for no frames.
- Use whole numbers of waves per `phase`, or you will see the loop start again.
- Return premultiplied color: multiply red, green and blue by alpha.
- Do not name a uniform after a built-in function, such as `distance` or `length`. It does not compile.
- A name you did not declare throws an error that lists the ones you did.
