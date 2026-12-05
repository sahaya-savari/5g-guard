"""Generate original 5G Guard vector and PNG assets. Requires Pillow."""
from pathlib import Path
import json
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[1]
OUT = ROOT / 'assets'
NAVY = '#101D32'
TEAL = '#52E0BF'
WHITE = '#FFFFFF'
ICON_BG = '#F3EEE4'
INK = '#21231F'
ORANGE = '#C84827'
# Corner brackets frame the network label like a monitoring reticle.
UPPER_CORNER = ((111, 169), (111, 124), (157, 124))
LOWER_CORNER = ((355, 388), (401, 388), (401, 343))
FIVE = ((229, 187), (151, 187), (145, 251), (204, 251),
        (230, 271), (230, 301), (209, 324), (144, 324))
GEE = ((366, 187), (309, 187), (275, 216), (275, 295),
       (305, 324), (369, 324), (369, 259), (333, 259))

def mark(first, second):
    return ''.join(
        f'<polyline points="{" ".join(f"{x},{y}" for x,y in points)}" '
        f'fill="none" stroke="{color}" stroke-width="{width}" '
        'stroke-linecap="round" stroke-linejoin="round"/>'
        for points, color, width in ((UPPER_CORNER, second, 20), (LOWER_CORNER, second, 20), (FIVE, first, 29), (GEE, first, 29))
    )

def svg(body, size=512):
    return f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 {size} {size}">{body}</svg>\n'

def draw_icon(size, background=True, color=TEAL):
    scale = 4
    im = Image.new('RGBA', (512*scale, 512*scale), ICON_BG if background else (0,0,0,0))
    draw = ImageDraw.Draw(im)
    colors = (INK, ORANGE) if color == TEAL else (color, color)
    for path, ink, width in ((UPPER_CORNER, colors[1], 20), (LOWER_CORNER, colors[1], 20), (FIVE, colors[0], 29), (GEE, colors[0], 29)):
        points = [(x*scale, y*scale) for x,y in path]
        draw.line(points, fill=ink, width=width*scale)
        radius = width*scale/2
        for x,y in points:
            draw.ellipse((x-radius, y-radius, x+radius, y+radius), fill=ink)
    return im.resize((size,size), Image.Resampling.LANCZOS)

def main():
    for folder in ['brand','icons','launcher/android','launcher/ios','splash','preview']:
        (OUT/folder).mkdir(parents=True,exist_ok=True)
    (OUT/'brand/app-icon.svg').write_text(svg(f'<path fill="{ICON_BG}" d="M0 0h512v512H0z"/>'+mark(INK, ORANGE)),encoding='utf-8')
    (OUT/'brand/mark.svg').write_text(svg(mark(INK, ORANGE)),encoding='utf-8')
    (OUT/'brand/mark-monochrome.svg').write_text(svg(mark('currentColor', 'currentColor')),encoding='utf-8')
    def launcher(size):
        return draw_icon(size).convert('RGB')

    launcher(1024).save(OUT/'launcher/app-icon-1024.png')
    launcher(512).save(OUT/'launcher/android/play-store-512.png')
    draw_icon(432,False).save(OUT/'launcher/android/adaptive-foreground-432.png')
    Image.new('RGB',(432,432),ICON_BG).save(OUT/'launcher/android/adaptive-background-432.png')
    draw_icon(432,False,WHITE).save(OUT/'launcher/android/adaptive-monochrome-432.png')
    draw_icon(256,False,WHITE).save(OUT/'launcher/android/notification-mark-source.png')
    for density,size in [('mdpi',48),('hdpi',72),('xhdpi',96),('xxhdpi',144),('xxxhdpi',192)]:
        launcher(size).save(OUT/f'launcher/android/legacy-{density}.png')
    # Reusable opaque square artwork. Generate the project's exact asset-catalog
    # slots from these when Flutter scaffolding establishes target requirements.
    for size in [20,29,40,58,60,76,80,87,120,152,167,180,1024]:
        launcher(size).save(OUT/f'launcher/ios/icon-{size}.png')
    draw_icon(512,False,WHITE).save(OUT/'splash/mark-dark.png')
    draw_icon(512,False,NAVY).save(OUT/'splash/mark-light.png')
    paths = {
      'home':'<path d="m3 10 9-7 9 7v10H3Z"/><path d="M9 20v-7h6v7"/>',
      'activity':'<path d="M3 12h4l3-7 4 14 3-7h4"/>',
      'settings':'<path d="M4 6h16M4 12h16M4 18h16"/><circle cx="8" cy="6" r="2"/><circle cx="16" cy="12" r="2"/><circle cx="10" cy="18" r="2"/>',
      'pause':'<path d="M8 5v14M16 5v14"/>',
      'resume':'<path d="m8 4 12 8-12 8Z"/>',
      'signal':'<path d="M4 19v-3M9 19v-7M14 19V8M19 19V4"/>',
      'wifi':'<path d="M3 8a15 15 0 0 1 18 0M6 12a10 10 0 0 1 12 0M9 16a5 5 0 0 1 6 0"/><circle cx="12" cy="20" r=".5"/>',
      'offline':'<path d="m3 3 18 18M4 19v-3M9 19v-5M14 19v-2M19 12V4"/>',
      'info':'<circle cx="12" cy="12" r="9"/><path d="M12 11v6M12 7h.01"/>',
      'warning':'<path d="M12 3 22 21H2Z"/><path d="M12 9v5M12 17h.01"/>',
      'history':'<path d="M3 11a9 9 0 1 1 2 7M3 4v7h7M12 7v5l3 2"/>',
      'check':'<path d="m5 12 4 4L19 6"/>',
      'close':'<path d="m6 6 12 12M18 6 6 18"/>',
      'chevron-down':'<path d="m6 9 6 6 6-6"/>',
      'export':'<path d="M12 15V3m-4 4 4-4 4 4M4 13v8h16v-8"/>',
      'delete':'<path d="M3 6h18M9 6V3h6v3M6 6l1 15h10l1-15M10 10v7M14 10v7"/>',
    }
    for name,body in paths.items():
        content=f'<g fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round">{body}</g>'
        (OUT/f'icons/{name}.svg').write_text(svg(content,24),encoding='utf-8')
    tokens={'brand':{'navy':NAVY,'mint':TEAL},'light':{'background':'#F5F7FA','surface':'#FFFFFF','text':'#101D32','secondaryText':'#526176','action':'#126B58'},'dark':{'background':'#0B1423','surface':'#152238','text':'#F3F7FC','secondaryText':'#B0BED0','action':TEAL},'status':{'warning':'#A45108','error':'#B42335'},'spacing':[4,8,12,16,24,32,48],'touchTarget':48}
    (OUT/'brand/design-tokens.json').write_text(json.dumps(tokens,indent=2)+'\n')
    preview=Image.new('RGB',(1200,560),'#F5F7FA')
    preview.paste(launcher(320),(50,50))
    preview.paste(launcher(180),(440,100))
    preview.paste(launcher(96),(680,140))
    preview.paste(launcher(48),(840,164))
    d=ImageDraw.Draw(preview)
    d.text((50,410),'5G GUARD  /  5G connection monitor',fill=NAVY,font_size=28)
    d.text((50,465),'Opaque launcher / transparent splash / monochrome source / scalable UI icons',fill='#526176',font_size=20)
    preview.save(OUT/'preview/brand-sheet.png')
    print(f'Generated {len(list(OUT.rglob("*.*")))} assets under {OUT}')

if __name__=='__main__':
    main()
