import test from 'node:test'
import assert from 'node:assert/strict'
import {
  DEFAULT_PAGE_SIZE,
  DEFAULT_SORT,
  normalizePage,
  normalizePageSize,
  normalizeSort,
  clampPage,
  buildPageItems
} from '../src/utils/pagination.js'

test('normalizePage accepts positive integers up to 2147483647 and falls back to 1', () => {
  assert.equal(normalizePage('1'), 1)
  assert.equal(normalizePage('54'), 54)
  assert.equal(normalizePage('2147483647'), 2147483647)
  assert.equal(normalizePage(3), 3)
  assert.equal(normalizePage('2147483648'), 1)
  assert.equal(normalizePage('9999999999'), 1)
  assert.equal(normalizePage('10xyz'), 1)
  assert.equal(normalizePage('0'), 1)
  assert.equal(normalizePage('-2'), 1)
  assert.equal(normalizePage('abc'), 1)
  assert.equal(normalizePage('2.5'), 1)
  assert.equal(normalizePage(''), 1)
  assert.equal(normalizePage(undefined), 1)
})

test('normalizePageSize accepts only exact 10/20/50 integers and defaults to 10', () => {
  assert.equal(DEFAULT_PAGE_SIZE, 10)
  assert.equal(normalizePageSize('10'), 10)
  assert.equal(normalizePageSize('20'), 20)
  assert.equal(normalizePageSize('50'), 50)
  assert.equal(normalizePageSize(20), 20)
  assert.equal(normalizePageSize('20xyz'), 10)
  assert.equal(normalizePageSize('20.5'), 10)
  assert.equal(normalizePageSize('10.0'), 10)
  assert.equal(normalizePageSize('15'), 10)
  assert.equal(normalizePageSize('100'), 10)
  assert.equal(normalizePageSize('bad'), 10)
})

test('normalizeSort accepts popular/latest/rating and defaults to popular', () => {
  assert.equal(DEFAULT_SORT, 'popular')
  assert.equal(normalizeSort('popular'), 'popular')
  assert.equal(normalizeSort('latest'), 'latest')
  assert.equal(normalizeSort('rating'), 'rating')
  assert.equal(normalizeSort('unknown'), 'popular')
  assert.equal(normalizeSort(null), 'popular')
})

test('clampPage keeps page within 1..totalPages or 1 when empty', () => {
  assert.equal(clampPage(1, 0), 1)
  assert.equal(clampPage(9, 0), 1)
  assert.equal(clampPage(0, 10), 1)
  assert.equal(clampPage(5, 10), 5)
  assert.equal(clampPage(15, 10), 10)
})

test('buildPageItems handles empty, short, and 535-item (54-page) lists with ellipsis', () => {
  assert.deepEqual(buildPageItems(1, 0), [])
  assert.deepEqual(buildPageItems(1, 1), [1])
  assert.deepEqual(buildPageItems(4, 7), [1, 2, 3, 4, 5, 6, 7])
  assert.deepEqual(buildPageItems(1, 54), [1, 2, 3, 4, '...', 54])
  assert.deepEqual(buildPageItems(5, 54), [1, '...', 4, 5, 6, '...', 54])
  assert.deepEqual(buildPageItems(54, 54), [1, '...', 51, 52, 53, 54])
  assert.deepEqual(buildPageItems(99, 54), [1, '...', 51, 52, 53, 54])
})
