import assert from 'node:assert/strict'
import test from 'node:test'
import {
  SKIN_SIZE,
  faceRect,
  floodFill,
  getPixel,
  mirrorTexel,
  partBox,
  regionAt,
  setPixel,
  shade,
  templateSkin,
  upgradeLegacy
} from '../src/shared/skinLayout.ts'

test('texels map to the face they belong to', () => {
  assert.deepEqual(regionAt(12, 12, false)?.face, 'front')
  assert.equal(regionAt(12, 12, false)?.box.part, 'head')
  assert.equal(regionAt(44, 12, false)?.box.layer, 'overlay')
  assert.equal(regionAt(0, 0, false), null)
  // A slim arm is a pixel narrower, so the classic arm's last column is unused.
  assert.equal(regionAt(47, 20, false)?.box.part, 'rightArm')
  assert.equal(regionAt(54, 20, true), null)
})

test('mirroring swaps the arms and flips the column', () => {
  const right = faceRect(partBox('rightArm', 'base', false), 'front')
  const left = faceRect(partBox('leftArm', 'base', false), 'front')
  assert.deepEqual(mirrorTexel(right.u, right.v + 3, false), [left.u + left.w - 1, left.v + 3])
  // The head mirrors onto itself.
  assert.deepEqual(mirrorTexel(8, 8, false), [15, 8])
  // A side face lands on the opposite side.
  const side = mirrorTexel(0, 10, false)!
  assert.equal(regionAt(side[0], side[1], false)?.face, 'left')
})

test('a fill stays on its own face', () => {
  const pixels = new Uint8ClampedArray(SKIN_SIZE * SKIN_SIZE * 4)
  const front = faceRect(partBox('body', 'base', false), 'front')
  const filled = floodFill(pixels, front.u, front.v, [255, 0, 0, 255], front)
  assert.equal(filled, front.w * front.h)
  assert.deepEqual(getPixel(pixels, front.u - 1, front.v), [0, 0, 0, 0])
})

test('an old 64×32 skin gains mirrored left limbs', () => {
  const pixels = new Uint8ClampedArray(SKIN_SIZE * SKIN_SIZE * 4)
  const rightFront = faceRect(partBox('rightLeg', 'base', false), 'front')
  setPixel(pixels, rightFront.u, rightFront.v, [1, 2, 3, 255])
  upgradeLegacy(pixels)
  const leftFront = faceRect(partBox('leftLeg', 'base', false), 'front')
  assert.deepEqual(getPixel(pixels, leftFront.u + leftFront.w - 1, leftFront.v), [1, 2, 3, 255])
})

test('the template covers every base face and no overlay', () => {
  const pixels = templateSkin(false)
  assert.equal(getPixel(pixels, 12, 12)[3], 255)
  assert.equal(getPixel(pixels, 44, 12)[3], 0)
  assert.deepEqual(shade([100, 100, 100, 255], -0.5), [50, 50, 50, 255])
})
