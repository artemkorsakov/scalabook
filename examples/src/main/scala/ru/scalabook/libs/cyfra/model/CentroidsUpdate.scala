package ru.scalabook.libs.cyfra.model

import io.circe.{Decoder, Encoder}

/** Request to update segment centroids */
final case class CentroidsUpdate(labels: Vector[String], values: Array[Float])
    derives Decoder, Encoder

/** Response with current centroids */
final case class CentroidsResponse(
    labels: Vector[String],
    numClusters: Int,
    numFeatures: Int
) derives Decoder, Encoder
