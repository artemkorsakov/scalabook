package ru.scalabook.libs.cyfra.model

import io.circe.{Decoder, Encoder}

/** Raw transaction event */
final case class Transaction(
    customerId: Long,
    timestamp: Long,
    amount: Double,
    items: Int,
    category: Int,
    channel: String,
    discountPct: Double
) derives Decoder, Encoder

/** Customer behavioral profile with 50 features */
final case class CustomerProfile(
    customerId: Long,
    features: Array[Float],
    transactionCount: Int,
    lastUpdate: Long,
    totalSpend: Double,
    lastTransactionDays: Int
)

/** Segment assignment with fuzzy membership */
final case class CustomerSegment(
    customerId: Long,
    segmentName: String,
    confidence: Float,
    memberships: Map[String, Float],
    assignedAt: Long
) derives Decoder, Encoder

/** Segment statistics */
final case class SegmentInfo(
    name: String,
    customerCount: Int,
    avgLifetimeValue: Double,
    avgRecency: Double
) derives Decoder, Encoder

/** API response models */
final case class CustomerResponse(
    customerId: Long,
    segment: String,
    confidence: Float,
    topSegments: List[(String, Float)],
    lifetimeValue: Double,
    daysSinceLastTransaction: Int,
    transactionCount: Int
) derives Decoder, Encoder

final case class SegmentsResponse(
    segments: List[SegmentInfo],
    totalCustomers: Int,
    lastUpdated: Long
) derives Decoder, Encoder

final case class HealthStatus(status: String, clustersActive: Int)
    derives Decoder, Encoder

final case class ErrorResponse(error: String)
    derives Decoder, Encoder

final case class BatchResponse(accepted: Int, message: String)
    derives Decoder, Encoder
