package ru.scalabook.libs.cyfra.repository

import cats.effect.IO
import ru.scalabook.libs.cyfra.model.{CustomerSegment, SegmentInfo}

trait CustomerSegmentRepository:

  def upsert(segment: CustomerSegment): IO[Unit]

  def upsertBatch(segments: List[CustomerSegment]): IO[Unit]

  def get(customerId: Long): IO[Option[CustomerSegment]]

  def getStats(profiles: List[(Long, Double)]): IO[List[SegmentInfo]]
