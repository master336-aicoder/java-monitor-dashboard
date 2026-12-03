package buffer

import "github.com/gien/monitor-agent/internal/model"

// Ring is a bounded FIFO queue that drops the oldest points when full so a
// network outage can never exhaust agent memory.
type Ring struct {
	items   []model.Point
	cap     int
	dropped int64
}

func New(capacity int) *Ring {
	if capacity <= 0 {
		capacity = 5000
	}
	return &Ring{items: make([]model.Point, 0, capacity), cap: capacity}
}

// Push appends points, evicting the oldest entries beyond capacity.
func (r *Ring) Push(points []model.Point) {
	for _, p := range points {
		if len(r.items) >= r.cap {
			r.items = r.items[1:]
			r.dropped++
		}
		r.items = append(r.items, p)
	}
}

// Peek returns up to n points from the head without removing them.
func (r *Ring) Peek(n int) []model.Point {
	if n <= 0 || n > len(r.items) {
		n = len(r.items)
	}
	out := make([]model.Point, n)
	copy(out, r.items[:n])
	return out
}

// Drop removes the first n points (call after the server accepted them).
func (r *Ring) Drop(n int) {
	if n <= 0 {
		return
	}
	if n >= len(r.items) {
		r.items = r.items[:0]
		return
	}
	r.items = r.items[n:]
}

func (r *Ring) Len() int { return len(r.items) }

func (r *Ring) Dropped() int64 { return r.dropped }