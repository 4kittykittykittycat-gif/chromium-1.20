//! Chromium terrain: builds the shape of a 16x16x16 chunk section for the graphics card, in a thread of its own.
//! Same results as Minecraft's own builder: which faces hide each other, soft shading in corners, light, water, random model
//! variants. The game sends its blocks once (numbers) and a table of what each number looks like.
mod mesh;
mod ao;
mod fluid;
mod sort;
mod vis;

use std::collections::HashMap;

pub type Key = (i32, i32, i32);

/// What the game says about one block state.
#[derive(Clone, Default)]
pub struct State {
    pub flags: u32,
    pub emission: u8,
    pub layer: u8,
    pub shade: f32,
    pub model: u32, // number of its model + 1, 0: none
    pub fluid: u8,  // 0 none, 1 water, 2 lava
    pub fluid_layer: u8,
    pub fluid_height: f32,
    pub offset: u8, // 0 none, 1 sideways, 2 also up and down
    pub offset_h: f32,
    pub offset_v: f32,
    pub seed: [i8; 3], // doors, beds and tall plants choose their look together with their other half
    pub faces: [u16; 6], // number of the shape each side covers
    pub tints: Vec<(u8, u32)>, // color by tint number: (0, rgb) fixed, (1 grass, 2 leaves, 3 water, ..)
}

pub const MODEL: u32 = 1;
pub const SOLID_RENDER: u32 = 2;
pub const EMISSIVE: u32 = 4;
pub const OCCLUDES: u32 = 8;
pub const BLOCKS_LIGHT: u32 = 16; // view blocking and lets no light through
pub const FULL_COLLISION: u32 = 32;
pub const SMOOTH: u32 = 64; // gives no light itself: soft shading
pub const PICKY: u32 = 128; // glass, panes, ice: doesn't show its side to some neighbors
pub const OVERLAY: u32 = 256; // water has another picture against it
pub const SOLID: u32 = 512;
pub const MOVES_NOT: u32 = 1024; // stops water
pub const FOREIGN: u32 = 2048; // can't be built here (a mod's own model): the game builds the section

/// One flat piece of a model, as the game has it: 4 corners of position, color and place in the texture.
#[derive(Clone)]
pub struct Quad {
    pub pos: [[f32; 3]; 4],
    pub color: [[u8; 4]; 4],
    pub uv: [[f32; 2]; 4],
    pub dir: u8,
    pub tint: i32,
    pub shade: bool,
    pub emission: u8,
}

/// Quads by the side they can be hidden by: down, up, north, south, west, east, none.
#[derive(Default)]
pub struct Shape {
    pub ao: bool,
    pub sides: [Vec<Quad>; 7],
}

/// A model: parts that are all drawn, each with one or more variants to choose from.
pub struct Model {
    pub multipart: bool,
    pub parts: Vec<Vec<(i32, u32)>>, // (weight, shape)
}

pub struct Section {
    pub states: Box<[u16; 4096]>,
    pub light: Box<[u8; 4096]>, // sky << 4 | block
    pub tint: [Option<Box<[u32; 256]>>; 4],
}

#[derive(Default)]
pub struct World {
    pub states: Vec<State>,
    pub masks: Vec<[u16; 16]>,
    pub shapes: Vec<Shape>,
    pub models: Vec<Model>,
    pub sections: HashMap<Key, Section>,
    pub shades: [f32; 7], // down, up, north, south, west, east, without shade
    pub smooth: bool,
    pub empty_sky: u8,
    pub old_water: bool,
    pub new_random: bool,
    pub small_random: bool, // 1.14.4's own quick random numbers
    pub small: bool,        // corners of 20 bytes: what 1.14.4 draws with
    pub baked: bool,        // the pieces of a model have their shade in their color (1.15)
    pub bare_hides: bool,   // a side without a shape hides behind anything that isn't see-through (1.14)
    pub sprites: [[f32; 5]; 5], // water still, flowing, overlay, lava still, flowing: u0 u1 v0 v1 and how much they shrink
    pub picky: HashMap<(u16, u16, u8), bool>,
    pub asked: Vec<u32>,
    pub see_through: HashMap<Key, (Vec<u8>, [f32; 3])>,
    pub out: Vec<u8>,
    pub layers: [Vec<u8>; 6],
    pub area: mesh::Area,
}

static mut WORLD: Option<World> = None;

#[allow(static_mut_refs)]
pub fn world() -> &'static mut World {
    unsafe { WORLD.get_or_insert_with(World::default) }
}

struct Read<'a>(&'a [u8], usize);
impl<'a> Read<'a> {
    fn u8(&mut self) -> u8 {
        self.1 += 1;
        self.0[self.1 - 1]
    }
    fn u16(&mut self) -> u16 {
        self.u8() as u16 | (self.u8() as u16) << 8
    }
    fn u32(&mut self) -> u32 {
        self.u16() as u32 | (self.u16() as u32) << 16
    }
    fn f32(&mut self) -> f32 {
        f32::from_bits(self.u32())
    }
    fn more(&self) -> bool {
        self.1 < self.0.len()
    }
}

#[no_mangle]
pub extern "C" fn alloc(size: usize) -> *mut u8 {
    let mut v = Vec::<u8>::with_capacity(size.max(8));
    let p = v.as_mut_ptr();
    std::mem::forget(v);
    p
}

/// # Safety
/// p and size are from alloc.
#[no_mangle]
pub unsafe extern "C" fn free(p: *mut u8, size: usize) {
    drop(Vec::from_raw_parts(p, 0, size.max(8)));
}

/// The game's tables. Pieces, each starting with what it is:
/// 1 general, 2 shape a side covers, 3 quads, 4 model, 5 block state, 6 answer about a picky side, 9 forget everything
/// # Safety
/// p..p+len is readable.
#[no_mangle]
pub unsafe extern "C" fn tables(p: *const u8, len: usize) {
    learn(world(), std::slice::from_raw_parts(p, len));
}

pub fn learn(w: &mut World, bytes: &[u8]) {
    let mut r = Read(bytes, 0);
    while r.more() {
        match r.u8() {
            1 => {
                let f = r.u8();
                w.smooth = f & 1 != 0;
                w.old_water = f & 2 != 0;
                w.empty_sky = if f & 4 != 0 { 0xF0 } else { 0 };
                w.new_random = f & 8 != 0;
                w.small = f & 16 != 0;
                w.bare_hides = f & 32 != 0;
                w.baked = f & 128 != 0;
                w.small_random = f & 64 != 0;
                for s in w.shades.iter_mut() {
                    *s = r.f32();
                }
                for s in w.sprites.iter_mut() {
                    for v in s.iter_mut() {
                        *v = r.f32();
                    }
                }
            }
            2 => {
                let mut m = [0u16; 16];
                for v in m.iter_mut() {
                    *v = r.u16();
                }
                w.masks.push(m);
            }
            3 => {
                let mut s = Shape { ao: r.u8() != 0, ..Default::default() };
                for side in s.sides.iter_mut() {
                    for _ in 0..r.u16() {
                        let mut q = Quad { pos: [[0.0; 3]; 4], color: [[255; 4]; 4], uv: [[0.0; 2]; 4], dir: 0, tint: -1, shade: true, emission: 0 };
                        for i in 0..4 {
                            q.pos[i] = [r.f32(), r.f32(), r.f32()];
                            q.color[i] = r.u32().to_le_bytes();
                            q.uv[i] = [r.f32(), r.f32()];
                        }
                        let b = r.u8();
                        q.dir = b & 7;
                        q.shade = b & 8 != 0;
                        q.emission = b >> 4;
                        q.tint = r.u8() as i8 as i32;
                        side.push(q);
                    }
                }
                w.shapes.push(s);
            }
            4 => {
                let multipart = r.u8() != 0;
                let n = r.u8();
                let parts = (0..n).map(|_| (0..r.u16()).map(|_| (r.u32() as i32, r.u32())).collect()).collect();
                w.models.push(Model { multipart, parts });
            }
            5 => {
                let id = r.u16() as usize;
                let mut s = State { flags: r.u32(), emission: r.u8(), layer: r.u8(), shade: r.f32(), model: r.u32(), fluid: r.u8(), fluid_layer: r.u8(), fluid_height: r.f32(), offset: r.u8(), offset_h: r.f32(), offset_v: r.f32(), ..Default::default() };
                for v in s.seed.iter_mut() {
                    *v = r.u8() as i8;
                }
                for v in s.faces.iter_mut() {
                    *v = r.u16();
                }
                for _ in 0..r.u8() {
                    s.tints.push((r.u8(), r.u32()));
                }
                if w.states.len() <= id {
                    w.states.resize(id + 1, State::default());
                }
                w.states[id] = s;
            }
            6 => {
                let (a, b, d, v) = (r.u16(), r.u16(), r.u8(), r.u8());
                w.picky.insert((a, b, d), v != 0);
            }
            9 => {
                let sections = std::mem::take(&mut w.sections);
                *w = World { sections, ..Default::default() };
            }
            10 => w.sections.clear(),
            x => panic!("table {x}"),
        }
    }
}

/// The blocks, light and colors of a section. flags: 1 blocks (u16 x 4096), 2 block light (2048 bytes), 4 sky light (2048 bytes),
/// 8, 16, 32, 64: colors by column of grass, leaves, water, dry leaves (u32 x 256). What isn't there stays as it was.
/// # Safety
/// p points to what flags says.
#[no_mangle]
pub unsafe extern "C" fn section(x: i32, y: i32, z: i32, flags: u32, p: *const u8) {
    let size = (if flags & 1 != 0 { 8192 } else { 0 }) + 2048 * ((flags >> 1 & 1) + (flags >> 2 & 1)) as usize + 1024 * (flags >> 3 & 15).count_ones() as usize;
    put_section(world(), (x, y, z), flags, std::slice::from_raw_parts(p, size));
}

pub fn put_section(w: &mut World, key: Key, flags: u32, bytes: &[u8]) {
    let sky = w.empty_sky;
    let s = w.sections.entry(key).or_insert_with(|| Section { states: Box::new([0; 4096]), light: Box::new([sky; 4096]), tint: [None, None, None, None] });
    let mut at = 0;
    if flags & 1 != 0 {
        for (i, v) in s.states.iter_mut().enumerate() {
            *v = bytes[i * 2] as u16 | (bytes[i * 2 + 1] as u16) << 8;
        }
        at = 8192;
    }
    for (bit, shift) in [(2, 0), (4, 4)] {
        if flags & bit != 0 {
            let keep = 0xF0u8 >> shift;
            for i in 0..4096 {
                let n = bytes[at + i / 2] >> (i & 1) * 4 & 15;
                s.light[i] = s.light[i] & keep | n << shift;
            }
            at += 2048;
        }
    }
    for t in 0..4 {
        if flags & 8 << t != 0 {
            let mut c = Box::new([0u32; 256]);
            for v in c.iter_mut() {
                *v = u32::from_le_bytes([bytes[at], bytes[at + 1], bytes[at + 2], bytes[at + 3]]);
                at += 4;
            }
            s.tint[t] = Some(c);
        }
    }
}

/// A section or a whole column (y = i32::MIN) is gone.
#[no_mangle]
pub extern "C" fn forget(x: i32, y: i32, z: i32) {
    let w = world();
    if y == i32::MIN {
        w.sections.retain(|k, _| k.0 != x || k.2 != z);
        w.see_through.retain(|k, _| k.0 != x || k.2 != z);
    } else {
        w.sections.remove(&(x, y, z));
        w.see_through.remove(&(x, y, z));
    }
}

/// Builds a section. rx, ry, rz: where it is in its region (its corners are counted from there). cx, cy, cz: the camera, from
/// the section's corner. Answers where the result is: status (0 ready, 1 the game must build it, 2 ask the game about picky
/// sides first), which sides see each other (36 bits in 2 numbers), then for each of 6 layers where and how long, then the
/// questions' place and number.
#[no_mangle]
#[allow(clippy::too_many_arguments)]
pub extern "C" fn build(x: i32, y: i32, z: i32, rx: f32, ry: f32, rz: f32, cx: f32, cy: f32, cz: f32) -> *const u8 {
    let w = world();
    let (status, seen) = mesh::build(w, (x, y, z), [rx, ry, rz]);
    if status == 0 {
        sort::keep(w, (x, y, z), [rx, ry, rz], [cx, cy, cz]);
    }
    answer(w, status, seen)
}

/// Sorts a section's see-through quads again for a camera that moved. Status 3: there are none.
#[no_mangle]
pub extern "C" fn resort(x: i32, y: i32, z: i32, cx: f32, cy: f32, cz: f32) -> *const u8 {
    let w = world();
    for l in w.layers.iter_mut() {
        l.clear();
    }
    let ok = sort::again(w, (x, y, z), [cx, cy, cz]);
    answer(w, if ok { 0 } else { 3 }, 0)
}

/// 20 bytes a corner: place in 1/256 of a block counted from 8 blocks before the region, color, picture in 1/32768, light in the middle of its spot.
fn shrink(l: &mut Vec<u8>) {
    let n = l.len() / 32;
    for i in 0..n {
        let (from, to) = (i * 32, i * 20);
        let v: [u8; 32] = l[from..from + 32].try_into().unwrap();
        let f = |o: usize| f32::from_le_bytes([v[o], v[o + 1], v[o + 2], v[o + 3]]);
        let mut b = [0u8; 20];
        for a in 0..3 {
            b[a * 2..a * 2 + 2].copy_from_slice(&(((f(a * 4) + 8.0) * 256.0) as i32 as u16).to_le_bytes());
        }
        b[8..12].copy_from_slice(&v[12..16]);
        for a in 0..2 {
            b[12 + a * 2..14 + a * 2].copy_from_slice(&((f(16 + a * 4) * 32768.0) as i32 as u16).to_le_bytes());
            b[16 + a * 2..18 + a * 2].copy_from_slice(&((((v[24 + a * 2] as u16) << 8) + 2048).to_le_bytes()));
        }
        l[to..to + 20].copy_from_slice(&b);
    }
    l.truncate(n * 20);
}

fn answer(w: &mut World, status: u32, seen: u64) -> *const u8 {
    if w.small && status == 0 {
        w.layers.iter_mut().for_each(shrink);
    }
    w.out.clear();
    let mut put = |v: u32| w.out.extend_from_slice(&v.to_le_bytes());
    put(status);
    put(seen as u32);
    put((seen >> 32) as u32);
    for l in &w.layers {
        put(l.as_ptr() as u32);
        put(l.len() as u32);
    }
    put(w.asked.as_ptr() as u32);
    put(w.asked.len() as u32);
    w.out.as_ptr()
}

/// How many sections are kept, for the debug line.
#[no_mangle]
pub extern "C" fn kept() -> usize {
    world().sections.len()
}
