#!/usr/bin/env python3
"""把 Natural Earth 1:50m 的海岸线/国界 GeoJSON 压成 App 内的二进制底图。

坐标直接烘焙成等距圆柱（Equirectangular）世界坐标：
    x = (lon + 180) / 360 * 2000      (0..2000)
    y = (90 - lat) / 180 * 1000       (0..1000)
每点 2 个 float32，环首为 int32 点数。文件布局：
    magic "QLM1" | int32 landRings | (int32 n | n*2 float32)* | int32 borderLines | (...)*
"""
import json
import struct
import sys

W, H = 2000.0, 1000.0


def rings_of(geom):
    t = geom["type"]
    if t == "Polygon":
        for ring in geom["coordinates"]:
            yield ring
    elif t == "MultiPolygon":
        for poly in geom["coordinates"]:
            for ring in poly:
                yield ring
    elif t == "LineString":
        yield geom["coordinates"]
    elif t == "MultiLineString":
        for line in geom["coordinates"]:
            yield line


def collect(path):
    data = json.load(open(path))
    out = []
    for feat in data["features"]:
        for ring in rings_of(feat["geometry"]):
            if len(ring) < 2:
                continue
            pts = []
            for lon, lat in [(p[0], p[1]) for p in ring]:
                x = (lon + 180.0) / 360.0 * W
                y = (90.0 - lat) / 180.0 * H
                pts.append((x, y))
            out.append(pts)
    return out


def write(out_path, land, borders):
    with open(out_path, "wb") as f:
        f.write(b"QLM1")
        f.write(struct.pack("<i", len(land)))
        for ring in land:
            f.write(struct.pack("<i", len(ring)))
            for x, y in ring:
                f.write(struct.pack("<ff", x, y))
        f.write(struct.pack("<i", len(borders)))
        for line in borders:
            f.write(struct.pack("<i", len(line)))
            for x, y in line:
                f.write(struct.pack("<ff", x, y))


if __name__ == "__main__":
    land = collect(sys.argv[1])
    borders = collect(sys.argv[2])
    write(sys.argv[3], land, borders)
    print("rings", len(land), "borders", len(borders),
          "points", sum(len(r) for r in land) + sum(len(r) for r in borders))