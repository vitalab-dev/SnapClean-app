import re

with open("app/src/main/res/drawable/ic_launcher_foreground.xml", "r") as f:
    content = f.read()

def scale_path(match):
    path_str = match.group(1)
    def replace_num(num_match):
        val = float(num_match.group(0))
        scaled = val * (108.0 / 512.0)
        return f"{scaled:.2f}".rstrip('0').rstrip('.')
    
    new_path = re.sub(r'-?\d+\.?\d*', replace_num, path_str)
    return f'android:pathData="{new_path}"'

scaled_content = re.sub(r'android:pathData="([^"]+)"', scale_path, content)

# Remove mountain translucent fill
scaled_content = scaled_content.replace('android:fillColor="#40FFFFFF"', 'android:fillColor="#00000000"')

vector_inner_match = re.search(r'<vector[^>]*>(.*)</vector>', scaled_content, re.DOTALL)
if vector_inner_match:
    inner = vector_inner_match.group(1).strip()
    new_vector = f'''<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">
    <group
        android:pivotX="54"
        android:pivotY="54"
        android:scaleX="0.64"
        android:scaleY="0.64">
{inner}
    </group>
</vector>'''
    with open("app/src/main/res/drawable/ic_launcher_foreground.xml", "w") as f:
        f.write(new_vector)
    print("Successfully scaled ic_launcher_foreground.xml")
else:
    print("Could not parse vector")
