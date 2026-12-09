import { describe, expect, it } from 'vitest'
import { ticket } from '../../test/tickets'
import { boardMove, groupLanes } from './board'

describe('groupLanes', () => {
  it('groups tickets into one lane per status in workflow order, ordered by sortOrder', () => {
    const lanes = groupLanes([
      ticket({ key: 'APP-1', status: 'REVIEW', sortOrder: 3000 }),
      ticket({ key: 'APP-2', status: 'IN_PROGRESS', sortOrder: 2000 }),
      ticket({ key: 'APP-3', status: 'REVIEW', sortOrder: 1000 }),
    ])

    expect(Object.keys(lanes)).toEqual([
      'BACKLOG',
      'DRAFT',
      'ANALYSIS',
      'IN_PROGRESS',
      'REVIEW',
      'DONE',
    ])
    expect(lanes.REVIEW.map((t) => t.key)).toEqual(['APP-3', 'APP-1'])
    expect(lanes.IN_PROGRESS.map((t) => t.key)).toEqual(['APP-2'])
    expect(lanes.DONE).toEqual([])
  })
})

describe('boardMove', () => {
  const lanes = groupLanes([
    ticket({ key: 'APP-1', status: 'DRAFT', sortOrder: 1000 }),
    ticket({ key: 'APP-2', status: 'REVIEW', sortOrder: 2000 }),
    ticket({ key: 'APP-3', status: 'REVIEW', sortOrder: 3000 }),
    ticket({ key: 'APP-4', status: 'REVIEW', sortOrder: 4000 }),
  ])
  const drop = (key: string, from: [string, number], to: [string, number] | null) =>
    boardMove(
      lanes,
      {
        draggableId: key,
        source: { droppableId: from[0], index: from[1] },
        destination: to && { droppableId: to[0], index: to[1] },
      },
      7,
    )

  it('moves a card into another lane after the card above it', () => {
    expect(drop('APP-1', ['DRAFT', 0], ['DONE', 0])).toEqual({
      ticketKey: 'APP-1',
      sprintId: 7,
      status: 'DONE',
      afterKey: undefined,
    })
    expect(drop('APP-1', ['DRAFT', 0], ['REVIEW', 0])?.afterKey).toBeUndefined()
    expect(drop('APP-1', ['DRAFT', 0], ['REVIEW', 2])?.afterKey).toBe('APP-3')
    expect(drop('APP-1', ['DRAFT', 0], ['REVIEW', 3])).toMatchObject({
      status: 'REVIEW',
      afterKey: 'APP-4',
    })
  })

  it('reorders within a lane and keeps the status', () => {
    expect(drop('APP-2', ['REVIEW', 0], ['REVIEW', 2])).toEqual({
      ticketKey: 'APP-2',
      sprintId: 7,
      status: 'REVIEW',
      afterKey: 'APP-4',
    })
    expect(drop('APP-4', ['REVIEW', 2], ['REVIEW', 0])?.afterKey).toBeUndefined()
  })

  it('ignores drops outside a lane and on the same position', () => {
    expect(drop('APP-1', ['DRAFT', 0], null)).toBeUndefined()
    expect(drop('APP-3', ['REVIEW', 1], ['REVIEW', 1])).toBeUndefined()
  })
})
