"""Render the PostgreSQL catalog to an SVG overview and linked domain sheets."""
import argparse
import json
import os
from collections import defaultdict
from html import escape
from pathlib import Path
from subprocess import check_output
from textwrap import wrap
from xml.etree import ElementTree

ROOT = Path(__file__).resolve().parents[1]
OUTPUT = ROOT / 'docs/database/erd'
# Three columns. A leading @ repeats an external parent, never a second table.
# Neighbouring panels use the same row count. Empty cells leave space for links.
PANELS = [
    ('markets', 'Markets & delivery', '#14645F', [
        '. market_holidays .',
        'delivery_zones markets locations',
        'delivery_cities . .']),
    ('accounts', 'Accounts & access', '#14645F', [
        'permissions staff_permissions addresses',
        'audit_events users guest_merges',
        'cart_items @product_variants wishlist_items']),
    ('catalog', 'Catalog & pricing', '#682F57', [
        '@images brands .',
        'product_pages products bundle_components',
        'concentrations fragrances product_variants',
        '. @markets product_prices']),
    ('fragrance', 'Fragrance composition', '#682F57', [
        'fragrance_translations fragrance_family_translations fragrance_families',
        '@fragrances fragrance_family_memberships perfumers',
        '. fragrance_perfumers note_translations',
        'fragrance_inspirations fragrance_notes notes']),
    ('media', 'Images & localized copy', '#785019', [
        '@brands brand_translations @fragrances',
        'images catalog_images @product_variants',
        'image_translations @products product_translations']),
    ('journal', 'Editorial journal', '#785019', [
        '@images article_translations .',
        '. articles article_products',
        '@users . @products']),
    ('orders', 'Orders & receipts', '#363F7F', [
        '@delivery_cities order_contacts guest_order_links',
        '@markets orders delivery_instructions',
        '@locations . order_items',
        '@users order_events @product_variants']),
    ('offers', 'Promotions & allocations', '#363F7F', [
        '@markets promotions promotion_products',
        '@orders order_discounts @products',
        '. . .',
        '@order_items order_item_discounts .']),
    ('inventory', 'Inventory & movements', '#225A79', [
        '@locations inventory @product_variants',
        '@orders order_item_components stock_movements',
        '@order_items . @users']),
    ('shipments', 'Shipments & custody', '#225A79', [
        '@orders carriers .',
        '@locations shipments shipment_items',
        '@users shipment_events @order_item_components']),
    ('payments', 'Payments & settlements', '#8D3D32', [
        '@orders payments @users',
        '@shipments settlement_items .',
        '. carrier_settlements @carriers']),
    ('returns', 'Returns & refunds', '#8D3D32', [
        '@orders returns return_items',
        '@users refunds @order_items',
        '. @payments .']),
]
WIDTH, HEIGHT = 324, 90
DX, DY = 516, 190
PANEL = 2 * DX + WIDTH + 72
INK, MUTED, RULE = '#241F33', '#505867', '#DADCE2'
PAPER, WHITE = '#F4F3F0', '#FFFFFF'
DELETE = {'a': 'NO ACTION', 'c': 'CASCADE', 'r': 'RESTRICT', 'n': 'SET NULL', 'd': 'SET DEFAULT'}
TYPES = {'timestamp with time zone': 'timestamptz', 'boolean': 'bool'}


def catalog():
    env = {k: v for k, v in os.environ.items() if not k.startswith('PG')}
    env.update(PGPASSFILE=str(ROOT / '.shop/.pgpass'), PGCONNECT_TIMEOUT='5')
    return json.loads(check_output([
        'psql', '-XwqAt', '-h', '127.0.0.1', '-p', '5432', '-U', 'perfumera_dev',
        '-d', 'perfumera', '-f', 'database/erd.sql'
    ], env=env, cwd=ROOT))


def child_count(table, key, parent):
    """A unique subset on the child side rules out a second matching row."""
    if not any(set(k) <= set(key['cols']) for k in [table['pk'], *table['unique']]):
        return '0..N'
    # A required reverse reference on the shared PK makes the contact mandatory.
    identity = {(a, b) for a, b in zip(key['cols'], key['refs']) if a in table['pk']}
    if len(identity) == len(table['pk']):
        for other in parent['links']:
            if other['parent'] == table['name'] and other['to'] == '1' and identity <= set(zip(other['refs'], other['cols'])):
                return '1'
    return '0..1'


def model(tables):
    owners = {}
    for n, (_, _, _, grid) in enumerate(PANELS):
        for name in ' '.join(grid).split():
            if name == '.' or name.startswith('@'):
                continue
            if name in owners:
                raise ValueError(f'Duplicate table {name}')
            owners[name] = n
    if set(owners) != tables.keys():
        raise ValueError(f'Update PANELS for {set(owners) ^ tables.keys()}')

    count = 0
    for name in owners:
        table = tables[name]
        table['name'] = name
        keys = table['keys']
        table['pk'], = [k['cols'] for k in keys if k['kind'] == 'p']
        table['unique'] = [k['cols'] for k in keys if k['kind'] == 'u']
        table['links'] = [k for k in keys if k['kind'] == 'f']
        nullable = {f['name'] for f in table['fields'] if f['nullable']}
        for key in table['links']:
            count += 1
            key['tag'] = f'F{count:02}'
            key['to'] = '0..1' if nullable.intersection(key['cols']) else '1'
    for table in tables.values():
        for key in table['links']:
            key['from'] = child_count(table, key, tables[key['parent']])
    return owners, count


def text(x, y, value, size=15, fill=INK, weight=400, face='sans', anchor='start'):
    return (f'<text x="{x}" y="{y}" class="{face}" font-size="{size}" font-weight="{weight}" '
            f'fill="{fill}" text-anchor="{anchor}">{escape(str(value))}</text>')


def box(x, y, w, h, fill=WHITE, radius=8, stroke='none', extra=''):
    return (f'<rect x="{x}" y="{y}" width="{w}" height="{h}" rx="{radius}" '
            f'fill="{fill}" stroke="{stroke}" {extra}/>')


def group(x, y, content, attrs=''):
    return f'<g transform="translate({x} {y})" {attrs}>\n' + '\n'.join(content) + '\n</g>'


def symbol(x, y, angle, cardinality, color):
    # Symbols point from the edge of the table into the connector.
    first = 'M1 -7 L14 0 L1 7' if cardinality == '0..N' else 'M7 -8 V8'
    second = '<path d="M16 -8 V8"/>' if cardinality == '1' else '<circle cx="20" cy="0" r="5.5" fill="white"/>'
    return (f'<g transform="translate({x} {y}) rotate({angle})" fill="none" stroke="{color}" '
            f'stroke-width="2.2"><path d="{first}"/>{second}</g>')


def link(key, source, target, shift, color):
    x, y = source
    u, v = target
    vertical = x == u
    if vertical:
        direction = 1 if v > y else -1
        x = u = x + shift
        y += direction * HEIGHT // 2
        v -= direction * HEIGHT // 2
        angle = 90 * direction
        path = f'M{x} {y} V{v}'
        tx, ty = x, y + direction * 43
    else:
        if abs(x - u) != DX:
            raise ValueError(f'Move non-adjacent nodes for {key["name"]}')
        direction = 1 if x < u else -1
        x += direction * WIDTH // 2
        u -= direction * WIDTH // 2
        y += shift[0]
        v += shift[1]
        angle = 0 if direction > 0 else 180
        tx, ty = x + direction * 48, y
        middle = (x + u) // 2 + direction * 14
        path = f'M{x} {y} H{x+direction*70} C{middle} {y} {middle} {v} {u-direction*28} {v} H{u}'
    tip = f'{key["name"]} · {mapping(key)} · {key["from"]} to {key["to"]}'
    return '\n'.join([
        f'<g id="{key["tag"]}" class="relation"><title>{escape(tip)}</title>',
        f'<path d="{path}" fill="none" stroke="{color}" stroke-width="2"/>',
        symbol(x, y, angle, key['from'], color), symbol(u, v, angle+180, key['to'], color),
        box(tx-20, ty-10, 40, 20, color, 5),
        text(tx, ty+4, key['tag'], 12, WHITE, 700, 'mono', 'middle'), '</g>'
    ])


def mapping(key):
    return f'{", ".join(key["cols"])} → {key["parent"]} ({", ".join(key["refs"])})'


def panel(index, tables, owners, detail):
    slug, title, color, grid = PANELS[index]
    nodes = {}
    for row, line in enumerate(grid):
        for col, raw in enumerate(line.split()):
            if raw != '.':
                name = raw.lstrip('@')
                row_position = 1.5 if (slug, name) in [('orders', 'orders'), ('fragrance', 'fragrances')] else row
                nodes[name] = (36 + WIDTH // 2 + DX * col, 139 + int(DY * row_position))
    owned = [t for t in nodes if owners[t] == index]
    edges = [(t, k) for t in owned for k in tables[t]['links']]
    h = 220 + (len(grid)-1)*DY
    items = [
        box(0, 0, PANEL, h, WHITE, 16, RULE),
        box(36, 24, 44, 32, color, 7), text(58, 46, f'{index+1:02}', 17, WHITE, 700, 'mono', 'middle'),
        text(97, 49, title, 27, INK, 700),
        text(PANEL-36, 47, f'{len(owned)} tables   /   {len(edges)} foreign keys', 16, MUTED, 500, 'sans', 'end')
    ]
    # Allocate independent ports for every FK, including parallel composite keys.
    ports = defaultdict(list)
    for child, key in edges:
        parent, tag = key['parent'], key['tag']
        for a, b in ((child, parent), (parent, child)):
            x, y = nodes[a]
            u, v = nodes[b]
            ports[a, (u > x)-(u < x), (v > y)-(v < y) if u == x else 0].append((v, tag))
    offsets = {}
    for (name, side, _), group_ports in ports.items():
        for j, (_, tag) in enumerate(sorted(group_ports)):
            distance = (2*j + 1 - len(group_ports)) * (13 if side else 36)
            if abs(distance) > (HEIGHT // 2 - 10 if side else WIDTH // 2 - 21):
                raise ValueError(f'Overcrowded ports on {name}')
            offsets[name, tag] = distance
    for child, key in edges:
        parent, tag = key['parent'], key['tag']
        delta = offsets[child, tag], offsets[parent, tag]
        if nodes[child][0] == nodes[parent][0]:
            if delta[0] != delta[1]:
                raise ValueError(f'Misaligned ports at {tag}')
            delta = delta[0]
        items.append(link(key, nodes[child], nodes[parent], delta, color))

    for name, (x, y) in nodes.items():
        owner = owners[name]
        outside = index != owner
        target = PANELS[owner][0] + '.svg' if not detail or outside else ''
        stroke = '#949CAB' if outside else color
        face = [
            box(0, 0, WIDTH, HEIGHT, '#F7F8FA' if outside else WHITE, 9, stroke,
                'stroke-width="1.6" stroke-dasharray="6 4"' if outside else 'stroke-width="1.8"'),
            text(16, 28, name, 16, INK, 700, 'mono')
        ]
        if outside:
            face.append(text(16, 60, f'{owner+1:02}   /   {PANELS[owner][1]}', 15, MUTED, 500))
        else:
            face.append(text(16, 54, 'PK', 13, color, 700, 'mono'))
            lines = wrap(', '.join(tables[name]['pk']), 32)
            if len(lines) > 2:
                raise ValueError(f'Key too long: {name}')
            face.extend(text(46, 54+18*j, line, 13, MUTED, 400, 'mono') for j, line in enumerate(lines))
        node = group(x-WIDTH//2, y-HEIGHT//2, face, f'data-{"ref" if outside else "entity"}="{name}"')
        items.append(f'<a href="{target}#table-{name}">{node}</a>')
    return group(0, 0, items, f'id="domain-{slug}"'), h


def card(name, table, color):
    width = (PANEL - 26) // 2
    body = [text(22, 36, name, 22, WHITE, 700, 'mono'),
            text(width-22, 35, f'{len(table["fields"])} fields', 15, WHITE, 400, 'sans', 'end')]
    for x, caption in [(20, 'KEY'), (76, 'COLUMN'), (318, 'TYPE'), (501, 'NULL'), (561, 'FOREIGN KEY')]:
        body.append(text(x, 84, caption, 12, MUTED, 700))
    y = 98
    for i, field in enumerate(table['fields']):
        col = field['name']
        fk = ' '.join(k['tag'] for k in table['links'] if col in k['cols'])
        badge = 'PK' if col in table['pk'] else 'UQ' if [col] in table['unique'] else ''
        body.append(group(0, y, [
            box(2, 0, width-4, 31, '#F3F5F7' if i%2 == 0 else WHITE, 0),
            text(20, 21, badge, 14, color, 700, 'mono'),
            text(76, 21, col + (' *' if field['generated'] else ''), 15, INK, 700 if badge == 'PK' else 400, 'mono'),
            text(318, 21, TYPES.get(field['type'], field['type']), 14, MUTED, 400, 'mono'),
            text(501, 21, 'yes' if field['nullable'] else '', 14, MUTED),
            text(561, 21, fk, 13, color, 700, 'mono')
        ], f'data-column="{col}"'))
        y += 31
    for key in table['links']:
        delete = 'ON DELETE ' + DELETE[key['removal']] + ('   /   DEFERRED' if key['deferred'] else '')
        body += [
            box(20, y+10, width-40, 1, RULE, 0),
            box(20, y+21, 44, 22, color, 5),
            text(42, y+37, key['tag'], 13, WHITE, 700, 'mono', 'middle'),
            text(76, y+37, f'{key["from"]}  →  {key["to"]}', 14, color, 700, 'mono'),
            text(width-20, y+36, delete, 12, MUTED, 700, 'sans', 'end')
        ]
        y += 46
        for line in wrap(mapping(key), 74):
            body.append(text(20, y+19, line, 14, INK, 400, 'mono'))
            y += 21
    y += 18
    background = [box(0, 0, width, y, WHITE, 12, RULE), box(0, 0, width, 58, color, 12),
                  box(0, 38, width, 20, color, 0)]
    return group(0, 0, [*background, *body], f'id="table-{name}"'), y


def header(width, title, summary, detail):
    accent = '#693356'
    petals = [f'<ellipse rx="11" ry="24" cy="-17" transform="rotate({angle})" fill="none" '
              'stroke="#9A713D" stroke-width="2.3"/>' for angle in range(0, 360, 45)]
    content = [
        group(44, 49, petals),
        text(112, 29, 'PERFUMERA    /    POSTGRESQL 18', 16, accent, 700),
        text(110, 79, title, 46, INK, 700, 'serif'),
        text(width-4, 70, summary, 19, MUTED, 500, 'sans', 'end'),
        box(0, 113, width, 1, '#C9C6CA', 0)
    ]
    if detail:
        content.append(f'<a href="overview.svg">{text(width-4, 29, "←  Full diagram", 17, accent, 700, "sans", "end")}</a>')
    content += [
        text(0, 153, 'RELATIONSHIPS', 15, accent, 700),
        box(185, 146, 52, 2, INK, 0), symbol(185, 147, 0, '1', INK),
        text(249, 153, 'Exactly one', 17),
        box(405, 146, 52, 2, INK, 0), symbol(405, 147, 0, '0..1', INK),
        text(469, 153, 'Zero or one', 17),
        box(635, 146, 52, 2, INK, 0), symbol(635, 147, 0, '0..N', INK),
        text(699, 153, 'Zero or many', 17),
        box(870, 136, 44, 22, accent, 5), text(892, 152, 'F01', 13, WHITE, 700, 'mono', 'middle'),
        text(927, 153, 'Foreign key on this end', 17),
        box(1160, 136, 34, 22, '#F7F8FA', 5, '#7B8192', 'stroke-dasharray="5 3"'),
        text(1206, 153, 'Table in another domain', 17)
    ]
    if not detail:
        content += [text(1512, 153, 'PK', 16, accent, 700, 'mono'), text(1552, 153, 'Primary key', 17),
                    text(width-4, 153, 'Select a table for columns, composite keys and deletion rules.', 18,
                         MUTED, 500, 'sans', 'end')]
    return group(44, 34, content)


def svg(width, height, title, description, elements):
    return f'''<svg xmlns="http://www.w3.org/2000/svg" width="{width}" height="{height}" viewBox="0 0 {width} {height}"
    role="graphics-document document" aria-labelledby="title" aria-describedby="description">
<title id="title">Perfumera · {escape(title)}</title>
<desc id="description">{escape(description)}</desc>
<style>
.sans {{ font-family: Arial, "Liberation Sans", sans-serif }}
.serif {{ font-family: Georgia, "Liberation Serif", serif }}
.mono {{ font-family: "Liberation Mono", "Courier New", monospace }}
a:hover rect, a:focus rect, g:target > rect:first-child {{ stroke: #B06814; stroke-width: 4 }}
.relation:hover > path {{ stroke-width: 4 }}
</style>
{box(0, 0, width, height, PAPER, 0)}
{chr(10).join(elements)}
</svg>
'''


def diagrams(tables):
    owners, count = model(tables)
    fields = sum(len(t['fields']) for t in tables.values())
    stats = f'{len(tables)} tables    /    {fields} columns    /    {count} foreign keys'
    overview = [header(PANEL*2+32, 'Entity relationships', stats, False)]
    top = 254
    for index, (slug, title, color, grid) in enumerate(PANELS):
        graph, height = panel(index, tables, owners, False)
        overview.append(group(44+(index%2)*(PANEL+32), top, [graph]))
        if index%2:
            top += height + 32

        group_names = [n for n in owners if owners[n] == index]
        summary = f'{len(group_names)} tables    /    {sum(len(tables[n]["fields"]) for n in group_names)} columns'
        graph, height = panel(index, tables, owners, True)
        y = 254 + height
        detail = [
            header(PANEL, 'Entity relationships', summary, True),
            group(44, 220, [graph]),
            text(44, y+30, 'Columns & references', 30, INK, 700, 'serif'),
            text(44, y+65, 'PK = primary key     •     UQ = single-column unique     •     * = generated column     •     NULL = yes when the column allows nulls', 17, MUTED),
            text(44, y+93, 'Each F number maps child columns to parent columns in order. Counts show children per parent, then parents per child.', 17, MUTED)
        ]
        bottoms = [y+124, y+124]
        cards = [card(name, tables[name], color) for name in group_names]
        for contents, card_height in sorted(cards, key=lambda item: -item[1]):
            col = 0 if bottoms[0] <= bottoms[1] else 1
            detail.append(group(44+col*((PANEL+26)//2), bottoms[col], [contents]))
            bottoms[col] += card_height + 26
        yield slug, svg(PANEL+88, max(bottoms)+18, title, ', '.join(group_names), detail)

    yield 'overview', svg(PANEL*2+120, top+12, 'Entity relationships',
                          f'{stats}. Each domain includes links to detailed column and key definitions.', overview)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--check', action='store_true', help='Fail on diagram drift without writing files')
    args = parser.parse_args()
    tables = catalog()
    rendered = dict(diagrams(tables))
    roots = {slug: ElementTree.fromstring(content) for slug, content in rendered.items()}
    overview = roots['overview']
    names = [node.get('data-entity') for node in overview.iter() if node.get('data-entity')]
    tags = [node.get('id') for node in overview.iter() if node.get('class') == 'relation']
    expected = [key['tag'] for table in tables.values() for key in table['links']]
    if sorted(names) != sorted(tables) or sorted(tags) != sorted(expected):
        raise ValueError('Incomplete or duplicated tables or relationships')
    for slug, root in roots.items():
        for node in root.findall('.//{*}a'):
            path, _, anchor = node.get('href').partition('#')
            target = roots[path.removesuffix('.svg') or slug]
            if anchor and target.find(f'.//*[@id="{anchor}"]') is None:
                raise ValueError(f'Broken link in {slug}: {anchor}')
        for node in root.findall('.//*[@data-entity]') if slug != 'overview' else []:
            name = node.get('data-entity')
            table = root.find(f'.//*[@id="table-{name}"]')
            fields = table.findall('.//*[@data-column]')
            if [f.get('data-column') for f in fields] != [f['name'] for f in tables[name]['fields']]:
                raise ValueError(f'Column drift in {name}')
    if not args.check:
        OUTPUT.mkdir(exist_ok=True)
    for slug, content in rendered.items():
        path = OUTPUT / (slug + '.svg')
        if args.check:
            if not path.exists() or path.read_text() != content:
                raise SystemExit(f'Out of date: {path}. Run python3 database/erd.py')
        else:
            path.write_text(content)
    print(f'ERD: {len(names)} tables, {len(tags)} relationships, {len(rendered)} SVGs')


if __name__ == '__main__':
    main()
