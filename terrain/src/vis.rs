//! Which sides of a section can be seen through it from which others (caves that don't connect aren't drawn).

/// 36 bits: side a * 6 + side b. Order: down, up, north, south, west, east.
pub fn seen(opaque: &[u64; 64], empty: usize) -> u64 {
    if 4096 - empty < 256 {
        return (1 << 36) - 1;
    }
    if empty == 0 {
        return 0;
    }
    let mut done = *opaque;
    let mut all = 0u64;
    let mut list: Vec<u16> = Vec::with_capacity(1024);
    for i in 0..4096usize {
        let (x, z, y) = (i & 15, i >> 4 & 15, i >> 8);
        if !(x == 0 || x == 15 || y == 0 || y == 15 || z == 0 || z == 15) || done[i >> 6] >> (i & 63) & 1 != 0 {
            continue;
        }
        done[i >> 6] |= 1 << (i & 63);
        list.push(i as u16);
        let mut sides = 0u32;
        while let Some(c) = list.pop() {
            let c = c as usize;
            let (x, z, y) = (c & 15, c >> 4 & 15, c >> 8);
            for (d, edge, n) in [
                (0, y == 0, c.wrapping_sub(256)),
                (1, y == 15, c + 256),
                (2, z == 0, c.wrapping_sub(16)),
                (3, z == 15, c + 16),
                (4, x == 0, c.wrapping_sub(1)),
                (5, x == 15, c + 1),
            ] {
                if edge {
                    sides |= 1 << d;
                } else if done[n >> 6] >> (n & 63) & 1 == 0 {
                    done[n >> 6] |= 1 << (n & 63);
                    list.push(n as u16);
                }
            }
        }
        for a in 0..6 {
            if sides >> a & 1 != 0 {
                all |= (sides as u64) << (a * 6);
            }
        }
    }
    all
}
