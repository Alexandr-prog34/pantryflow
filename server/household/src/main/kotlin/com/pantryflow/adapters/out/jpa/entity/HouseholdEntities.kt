package com.pantryflow.adapters.out.jpa.entity

import jakarta.persistence.Column
import jakarta.persistence.Embeddable
import jakarta.persistence.EmbeddedId
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.io.Serializable
import java.util.UUID

private val EMPTY_ID = UUID(0, 0)

@Entity
@Table(name = "users")
class UserJpaEntity(
    @Id var id: UUID = EMPTY_ID,
    @Column(nullable = false) var email: String = "",
    @Column(name = "display_name", nullable = false) var displayName: String = "",
)

@Entity
@Table(name = "households")
class HouseholdJpaEntity(
    @Id var id: UUID = EMPTY_ID,
    @Column(nullable = false) var name: String = "",
    @Column(name = "invite_code", nullable = false) var inviteCode: String = "",
)

@Embeddable
data class MembershipJpaId(
    @Column(name = "household_id") var householdId: UUID = EMPTY_ID,
    @Column(name = "user_id") var userId: UUID = EMPTY_ID,
) : Serializable

@Entity
@Table(name = "household_members")
class MembershipJpaEntity(
    @EmbeddedId var id: MembershipJpaId = MembershipJpaId(),
    @Column(nullable = false) var role: String = "",
)
