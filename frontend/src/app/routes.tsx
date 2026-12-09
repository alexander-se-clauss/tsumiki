import type { RouteObject } from 'react-router'
import { HomePage } from '../features/home/HomePage'

export const routes: RouteObject[] = [{ path: '*', element: <HomePage /> }]
