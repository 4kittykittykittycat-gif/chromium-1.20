use crate::ao::{self, Corners};
use crate::*;

pub const STEP: [[i32; 3]; 6] = [[0, -1, 0], [0, 1, 0], [0, 0, -1], [0, 0, 1], [-1, 0, 0], [1, 0, 0]];
/// Steps in the Area for down, up, north, south, west, east.
pub const WALK: [isize; 6] = [-400, 400, -20, 20, -1, 1];
pub const OPPOSITE: [usize; 6] = [1, 0, 3, 2, 5, 4];

/// The section with two blocks of its neighbors around it. Corners look two blocks far.
pub struct Area {
    pub ids: Vec<u16>,
    pub light: Vec<u8>,
}
impl Default for Area {
    fn default() -> Self {
        Area { ids: vec![0; 8000], light: vec![0; 8000] }
    }
}

pub fn at(x: i32, y: i32, z: i32) -> usize {
    ((x + 2) + (z + 2) * 20 + (y + 2) * 400) as usize
}

impl Area {
    fn fill(&mut self, sections: &HashMap<Key, Section>, key: Key, sky: u8) {
        for dy in -1..=1 {
            for dz in -1..=1 {
                for dx in -1..=1 {
                    let range = |d: i32| match d {
                        -1 => (-2, 0),
                        0 => (0, 16),
                        _ => (16, 18),
                    };
                    let ((x0, x1), (y0, y1), (z0, z1)) = (range(dx), range(dy), range(dz));
                    let s = sections.get(&(key.0 + dx, key.1 + dy, key.2 + dz));
                    let n = (x1 - x0) as usize;
                    for y in y0..y1 {
                        for z in z0..z1 {
                            let to = at(x0, y, z);
                            match s {
                                Some(s) => {
                                    let from = ((x0 & 15) | (z & 15) << 4 | (y & 15) << 8) as usize;
                                    self.ids[to..to + n].copy_from_slice(&s.states[from..from + n]);
                                    self.light[to..to + n].copy_from_slice(&s.light[from..from + n]);
                                }
                                None => {
                                    self.ids[to..to + n].fill(0);
                                    self.light[to..to + n].fill(sky);
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/// What building needs to see of the world.
pub struct View<'a> {
    pub states: &'a [State],
    pub masks: &'a [[u16; 16]],
    pub area: &'a Area,
    pub shades: &'a [f32; 7],
    pub sprites: &'a [[f32; 5]; 5],
    pub old_water: bool,
    pub baked: bool,
    pub bare_hides: bool,
}

static NOTHING: State = State { flags: 0, emission: 0, layer: 0, shade: 1.0, model: 0, fluid: 0, fluid_layer: 0, fluid_height: 0.0, offset: 0, offset_h: 0.0, offset_v: 0.0, seed: [0; 3], faces: [0; 6], tints: Vec::new() };

impl<'a> View<'a> {
    #[inline]
    pub fn state(&self, i: usize) -> &'a State {
        self.states.get(self.area.ids[i] as usize).unwrap_or(&NOTHING)
    }
    /// Light as the graphics card gets it: sky << 20 | block << 4, seen by this state.
    #[inline]
    pub fn light_for(&self, s: &State, i: usize) -> u32 {
        if s.flags & EMISSIVE != 0 {
            return 0xF000F0;
        }
        let l = self.area.light[i];
        ((l >> 4) as u32) << 20 | ((l & 15).max(s.emission) as u32) << 4
    }
    #[inline]
    pub fn light(&self, i: usize) -> u32 {
        self.light_for(self.state(i), i)
    }
    pub fn shade(&self, dir: usize, shade: bool) -> f32 {
        self.shades[if shade { dir } else { 6 }]
    }
    /// Does the side of b that touches a's side hide all of it?
    pub fn covered(&self, a: &State, b: &State, dir: usize) -> bool {
        if b.flags & OCCLUDES == 0 {
            return false;
        }
        let (Some(x), Some(y)) = (self.masks.get(a.faces[dir] as usize), self.masks.get(b.faces[OPPOSITE[dir]] as usize)) else { return false };
        let mut any = 0;
        for i in 0..16 {
            any |= x[i];
            if x[i] & !y[i] != 0 {
                return false;
            }
        }
        any != 0 || self.bare_hides // since 1.15 a side without a shape is always drawn
    }
}

pub fn seed(x: i32, y: i32, z: i32) -> i64 {
    let l = (x.wrapping_mul(3129871) as i64) ^ (z as i64).wrapping_mul(116129781) ^ y as i64;
    l.wrapping_mul(l).wrapping_mul(42317861).wrapping_add(l.wrapping_mul(11)) >> 16
}

/// 1.14.4's: xoshiro128** seeded with murmur mixing. Only long() is needed, its low half is the second number.
pub struct Small([u32; 4]);
impl Small {
    pub fn new(seed: i64) -> Self {
        let mut x = seed as u32 ^ (seed >> 32) as u32;
        let mut next = || {
            x = x.wrapping_add(0x9E3779B9);
            let mut z = (x ^ x >> 16).wrapping_mul(0x85EBCA6B);
            z = (z ^ z >> 13).wrapping_mul(0xC2B2AE35);
            z ^ z >> 16
        };
        let mut s = [next(), next(), next(), next()];
        if s == [0; 4] {
            s[0] = 1;
        }
        Small(s)
    }
    fn int(&mut self) -> u32 {
        let s = &mut self.0;
        let r = s[1].wrapping_mul(5).rotate_left(7).wrapping_mul(9);
        let t = s[1] << 9;
        s[2] ^= s[0];
        s[3] ^= s[1];
        s[1] ^= s[2];
        s[0] ^= s[3];
        s[2] ^= t;
        s[3] = s[3].rotate_left(11);
        r
    }
    pub fn long(&mut self) -> i64 {
        ((self.int() as i64) << 32) ^ self.int() as i64
    }
}

/// Java's Random.
pub struct Random(u64);
impl Random {
    pub fn new(seed: i64) -> Self {
        Random((seed as u64 ^ 0x5DEECE66D) & 0xFFFF_FFFF_FFFF)
    }
    fn next(&mut self, bits: u32) -> i32 {
        self.0 = self.0.wrapping_mul(0x5DEECE66D).wrapping_add(0xB) & 0xFFFF_FFFF_FFFF;
        (self.0 as i64 >> (48 - bits)) as i32
    }
    pub fn long(&mut self) -> i64 {
        ((self.next(32) as i64) << 32).wrapping_add(self.next(32) as i64)
    }
    pub fn below(&mut self, n: i32) -> i32 {
        if n & (n - 1) == 0 {
            return ((n as i64).wrapping_mul(self.next(31) as i64) >> 31) as i32;
        }
        loop {
            let i = self.next(31);
            let j = i % n;
            if i.wrapping_sub(j).wrapping_add(n - 1) >= 0 {
                return j;
            }
        }
    }
}

#[derive(Clone, Copy)]
struct Luck {
    new_way: bool,
    small: bool,
}

fn choose(variants: &[(i32, u32)], seed: i64, l: Luck) -> u32 {
    if variants.len() == 1 {
        return variants[0].1;
    }
    let total: i32 = variants.iter().map(|v| v.0).sum();
    let mut n = if l.small {
        (Small::new(seed).long() as i32).wrapping_abs() % total
    } else if l.new_way {
        Random::new(seed).below(total)
    } else {
        (Random::new(seed).long() as i32).wrapping_abs() % total
    };
    for v in variants {
        n -= v.0;
        if n < 0 {
            return v.1;
        }
    }
    variants[variants.len() - 1].1
}

#[derive(Clone, Copy)]
pub struct Vertex {
    pub pos: [f32; 3],
    pub color: [u8; 4],
    pub uv: [f32; 2],
    pub light: u32,
    pub normal: [i8; 3],
}

#[inline]
pub fn put(out: &mut Vec<u8>, v: &Vertex) {
    let mut b = [0u8; 32];
    for i in 0..3 {
        b[i * 4..i * 4 + 4].copy_from_slice(&v.pos[i].to_le_bytes());
    }
    b[12..16].copy_from_slice(&v.color);
    b[16..20].copy_from_slice(&v.uv[0].to_le_bytes());
    b[20..24].copy_from_slice(&v.uv[1].to_le_bytes());
    b[24..28].copy_from_slice(&v.light.to_le_bytes()); // block in the low half, sky in the high one
    for i in 0..3 {
        b[28 + i] = v.normal[i] as u8;
    }
    out.extend_from_slice(&b);
}

fn normal(dir: u8) -> [i8; 3] {
    let s = STEP[dir as usize];
    [s[0] as i8 * 127, s[1] as i8 * 127, s[2] as i8 * 127]
}

fn quad(out: &mut Vec<u8>, q: &Quad, at: [f32; 3], bright: &[f32; 4], light: &[u32; 4], tint: [f32; 3]) {
    let normal = normal(q.dir);
    for i in 0..4 {
        let c = q.color[i];
        let mut l = light[i];
        if q.emission > 0 {
            l = (l >> 20 & 15).max(q.emission as u32) << 20 | (l >> 4 & 15).max(q.emission as u32) << 4;
        }
        put(
            out,
            &Vertex {
                pos: [q.pos[i][0] + at[0], q.pos[i][1] + at[1], q.pos[i][2] + at[2]],
                color: [(c[0] as f32 * bright[i] * tint[0]) as i32 as u8, (c[1] as f32 * bright[i] * tint[1]) as i32 as u8, (c[2] as f32 * bright[i] * tint[2]) as i32 as u8, 255],
                uv: q.uv[i],
                light: l,
                normal,
            },
        );
    }
}

pub fn rgb(c: u32) -> [f32; 3] {
    [(c >> 16 & 255) as f32 / 255.0, (c >> 8 & 255) as f32 / 255.0, (c & 255) as f32 / 255.0]
}

fn tint(s: &State, n: i32, colors: &[Option<Box<[u32; 256]>>; 4], column: usize) -> [f32; 3] {
    if n < 0 {
        return [1.0; 3];
    }
    match s.tints.get(n as usize) {
        None => [1.0; 3],
        Some((0, c)) => rgb(*c),
        Some((k, c)) => rgb(colors[(*k as usize - 1).min(3)].as_ref().map_or(*c, |t| t[column])),
    }
}

pub fn build(w: &mut World, key: Key, region: [f32; 3]) -> (u32, u64) {
    for l in w.layers.iter_mut() {
        l.clear();
    }
    w.asked.clear();
    let mut area = std::mem::take(&mut w.area);
    area.fill(&w.sections, key, w.empty_sky);
    let mut layers = std::mem::take(&mut w.layers);
    let mut asked = std::mem::take(&mut w.asked);
    let none = [None, None, None, None];
    let colors = w.sections.get(&key).map_or(&none, |s| &s.tint);
    let v = View { states: &w.states, masks: &w.masks, area: &area, shades: &w.shades, sprites: &w.sprites, old_water: w.old_water, baked: w.baked, bare_hides: w.bare_hides };
    let luck = Luck { new_way: w.new_random, small: w.small_random };
    let (mut opaque, mut empty) = ([0u64; 64], 4096usize);
    let mut foreign = false;
    let mut corners = Corners::default();
    let mut chosen: Vec<u32> = Vec::new();

    for z in 0..16 {
        for y in 0..16 {
            for x in 0..16 {
                let here = at(x, y, z);
                if area.ids[here] == 0 {
                    continue;
                }
                let s = v.state(here);
                let column = (x + z * 16) as usize;
                if s.flags & SOLID_RENDER != 0 {
                    let i = (x | z << 4 | y << 8) as usize;
                    opaque[i >> 6] |= 1 << (i & 63);
                    empty -= 1;
                }
                if s.flags & FOREIGN != 0 {
                    foreign = true;
                }
                if s.fluid != 0 {
                    let c = if s.fluid == 1 { colors[2].as_ref().map_or(0x3F76E4, |t| t[column]) } else { 0xFFFFFF };
                    crate::fluid::build(&v, s, here, [x as f32 + region[0], y as f32 + region[1], z as f32 + region[2]], rgb(c), &mut layers[s.fluid_layer as usize % 6]);
                }
                if s.flags & MODEL == 0 || s.model == 0 {
                    continue;
                }
                let Some(model) = w.models.get(s.model as usize - 1) else { continue };
                let (wx, wy, wz) = (key.0 * 16 + x, key.1 * 16 + y, key.2 * 16 + z);
                chosen.clear();
                if model.parts.iter().any(|p| p.len() > 1) {
                    let first = seed(wx + s.seed[0] as i32, wy + s.seed[1] as i32, wz + s.seed[2] as i32);
                    if model.multipart {
                        let n = if luck.small { Small::new(first).long() } else { Random::new(first).long() };
                        for p in &model.parts {
                            chosen.push(choose(p, n, luck));
                        }
                    } else {
                        chosen.push(choose(&model.parts[0], first, luck));
                    }
                } else {
                    chosen.extend(model.parts.iter().map(|p| p[0].1));
                }
                let mut pos = [x as f32 + region[0], y as f32 + region[1], z as f32 + region[2]];
                if s.offset != 0 {
                    let n = seed(wx, 0, wz);
                    let side = |n: i64| ((((n & 15) as f32 / 15.0) as f64 - 0.5) * 0.5).clamp(-s.offset_h as f64, s.offset_h as f64) as f32;
                    pos[0] += side(n);
                    pos[2] += side(n >> 8);
                    if s.offset == 2 {
                        pos[1] += ((((n >> 4 & 15) as f32 / 15.0) as f64 - 1.0) * s.offset_v as f64) as f32;
                    }
                }
                let out = &mut layers[s.layer as usize % 6];
                let smooth = w.smooth && s.flags & SMOOTH != 0 && chosen.first().and_then(|c| w.shapes.get(*c as usize)).is_some_and(|m| m.ao);
                for side in 0..7usize {
                    let mut shown = false;
                    let mut flat = 0;
                    for c in &chosen {
                        let Some(shape) = w.shapes.get(*c as usize) else { continue };
                        let quads = &shape.sides[side];
                        if quads.is_empty() {
                            continue;
                        }
                        if side < 6 && !shown {
                            let there = (here as isize + WALK[side]) as usize;
                            let o = v.state(there);
                            if s.flags & PICKY != 0 && area.ids[there] != 0 {
                                let pair = (area.ids[here], area.ids[there], side as u8);
                                match w.picky.get(&pair) {
                                    Some(true) => break,
                                    Some(false) => {}
                                    None => {
                                        let (a, b) = (pair.0 as u32 | (pair.1 as u32) << 16, side as u32);
                                        if !asked.chunks(2).any(|q| q[0] == a && q[1] == b) {
                                            asked.push(a);
                                            asked.push(b);
                                        }
                                        break;
                                    }
                                }
                            }
                            if v.covered(s, o, side) {
                                break;
                            }
                            shown = true;
                            flat = v.light_for(s, there);
                        }
                        for q in quads {
                            let color = tint(s, q.tint, colors, column);
                            if smooth {
                                corners.calculate(&v, s, here, q);
                                quad(out, q, pos, &corners.bright, &corners.light, color);
                            } else {
                                let l = if side < 6 {
                                    flat
                                } else {
                                    let (_, next) = ao::reach(q, s, None);
                                    v.light_for(s, if next { (here as isize + WALK[q.dir as usize]) as usize } else { here })
                                };
                                let b = v.shade(q.dir as usize, q.shade);
                                quad(out, q, pos, &[b; 4], &[l; 4], color);
                            }
                        }
                    }
                }
            }
        }
    }
    let status = if foreign {
        1
    } else if !asked.is_empty() {
        2
    } else {
        0
    };
    w.area = area;
    w.layers = layers;
    w.asked = asked;
    (status, crate::vis::seen(&opaque, empty))
}
