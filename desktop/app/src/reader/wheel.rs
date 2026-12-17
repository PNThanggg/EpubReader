//! Turns mouse-wheel / trackpad scrolling into page turns.

/// Scroll distance (points) that turns a page.
const THRESHOLD: f32 = 40.0;
/// Mouse wheel: minimum time between two turns.
const NOTCH_DEBOUNCE: f64 = 0.35;
/// Trackpad: a swipe (including its momentum tail) ends after this long without scroll events.
const GESTURE_GAP: f64 = 0.25;

/// A trackpad swipe turns at most one page however long its momentum lasts; a mouse wheel turns
/// one page per notch, debounced.
pub struct WheelPager {
    acc: f32,
    last_turn: f64,
    last_event: f64,
    /// The current trackpad swipe already turned a page.
    spent: bool,
}

impl Default for WheelPager {
    fn default() -> Self {
        Self { acc: 0.0, last_turn: f64::NEG_INFINITY, last_event: f64::NEG_INFINITY, spent: false }
    }
}

impl WheelPager {
    /// Feeds one frame's scroll (points, positive = towards the next page). `precise` is true for
    /// trackpads. Returns +1 / -1 for a page turn, 0 otherwise.
    pub fn feed(&mut self, delta: f32, precise: bool, now: f64) -> i8 {
        if now - self.last_event > GESTURE_GAP {
            self.spent = false;
            self.acc = 0.0;
        }
        self.last_event = now;
        if precise && self.spent {
            return 0;
        }
        self.acc += delta;
        if self.acc.abs() < THRESHOLD || (!precise && now - self.last_turn <= NOTCH_DEBOUNCE) {
            return 0;
        }
        let dir = if self.acc > 0.0 { 1 } else { -1 };
        self.acc = 0.0;
        self.last_turn = now;
        self.spent = precise;
        dir
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    fn stream(p: &mut WheelPager, start: f64, secs: f64, delta: f32, precise: bool) -> i32 {
        let mut turns = 0;
        let mut t = start;
        while t < start + secs {
            turns += p.feed(delta, precise, t) as i32;
            t += 0.016;
        }
        turns
    }

    #[test]
    fn one_trackpad_swipe_with_long_momentum_turns_once() {
        let mut p = WheelPager::default();
        assert_eq!(stream(&mut p, 0.0, 2.0, 12.0, true), 1);
    }

    #[test]
    fn two_trackpad_swipes_turn_twice() {
        let mut p = WheelPager::default();
        assert_eq!(stream(&mut p, 0.0, 0.5, 12.0, true), 1);
        assert_eq!(stream(&mut p, 0.9, 0.5, -12.0, true), -1);
    }

    #[test]
    fn mouse_notches_each_turn_when_spaced() {
        let mut p = WheelPager::default();
        let turns: i32 = (0..4).map(|i| p.feed(40.0, false, i as f64 * 0.5) as i32).sum();
        assert_eq!(turns, 4);
    }

    #[test]
    fn small_scroll_does_not_turn() {
        let mut p = WheelPager::default();
        assert_eq!(p.feed(10.0, true, 0.0), 0);
        assert_eq!(p.feed(10.0, false, 1.0), 0);
    }
}
